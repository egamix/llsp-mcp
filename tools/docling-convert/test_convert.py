"""Story 9.1 conversion worker tests. Synthetic inputs only; the confidential decks are never used.

Run: python -m unittest discover -s tools/docling-convert
The PDF test needs the docling models and runs only when DOCLING_MODELS names that folder.
"""
import base64
import contextlib
import io
import json
import os
import socket
import tempfile
import unittest
from pathlib import Path

import convert
from convert import Block

PNG_1X1 = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==")


def fake_models(root):
    for name in convert.REQUIRED_MODELS:
        (root / name).mkdir(parents=True)
        (root / name / "weights.bin").write_bytes(name.encode())
    return root


def pptx_converter(_models):
    from docling.datamodel.base_models import InputFormat
    from docling.document_converter import DocumentConverter
    return DocumentConverter(allowed_formats=[InputFormat.PPTX])


def make_pptx(path):
    from pptx import Presentation
    from pptx.util import Inches
    deck = Presentation()
    slide = deck.slides.add_slide(deck.slide_layouts[1])
    slide.shapes.title.text = "Creating a view"
    slide.placeholders[1].text = "Use TLspViewBuilder &amp; friends\nCall build()"
    pictures = deck.slides.add_slide(deck.slide_layouts[6])
    image = path.with_suffix(".png")
    image.write_bytes(PNG_1X1)
    pictures.shapes.add_picture(str(image), Inches(1), Inches(1))
    image.unlink()
    deck.save(path)


class HeaderTest(unittest.TestCase):
    def test_header_round_trips_and_skips_missing_fields(self):
        fields = {"source": "a b.pdf", "sourceSha256": "ab", "sourceKind": "pdf", "notesBaseline": None,
                  "converter": "docling 1", "models": ["m@sha256:1", "n@sha256:2"]}
        with tempfile.TemporaryDirectory() as tmp:
            md = Path(tmp) / "a.md"
            md.write_text("\n".join(convert.header_lines(fields)) + "\n\nbody\n", encoding="utf-8")
            read = convert.read_header(md)
        self.assertEqual({"source": "a b.pdf", "sourceSha256": "ab", "sourceKind": "pdf", "converter": "docling 1"}, read)
        self.assertNotIn("notesBaseline", "\n".join(convert.header_lines(fields)))

    def test_missing_or_headerless_file_reads_empty(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.assertEqual({}, convert.read_header(Path(tmp) / "none.md"))
            plain = Path(tmp) / "plain.md"
            plain.write_text("# no header\n", encoding="utf-8")
            self.assertEqual({}, convert.read_header(plain))


class RenderTest(unittest.TestCase):
    def test_every_page_gets_a_marker_and_notes_follow_slide_content(self):
        tagged = [(Block(1, "heading", "Goal"), False), (Block(1, "list", "One"), False),
                  (Block(1, "list", "Two"), False), (Block(1, "text", "trainer remark"), True),
                  (Block(3, "code", "a();\nb();"), False)]
        text = convert.render({"source": "d.pdf"}, "page", 3, tagged)
        self.assertEqual(
            '---\nsource: "d.pdf"\n---\n\n<!-- page: 1 -->\n\n## Goal\n\n- One\n- Two\n\n<!-- notes -->\n\n'
            'trainer remark\n\n<!-- /notes -->\n\n<!-- page: 2 -->\n\n<!-- page: 3 -->\n\n```\na();\nb();\n```\n',
            text)
        self.assertNotIn("\r", text)

    def test_image_only_page_has_marker_and_no_placeholder(self):
        text = convert.render({}, "slide", 1, [])
        self.assertIn("<!-- slide: 1 -->", text)
        self.assertNotIn("image", text)


class PictureTest(unittest.TestCase):
    """Story 9.4: pictures are kept beside the markdown, logos and icons are left out."""
    @staticmethod
    def image(stripe):
        """A 64x32 picture with a bright vertical band at ``stripe`` (0-3): four distinct looks."""
        from PIL import Image
        im = Image.new("L", (64, 32), 0)
        im.paste(255, (stripe * 16, 0, stripe * 16 + 16, 32))
        return im

    def pic(self, page, box, caption="", stripe=1):
        return convert.Picture(page, box, caption, self.image(stripe), (box[2] - box[0], box[3] - box[1]))

    def test_logo_on_half_the_pages_and_icons_are_left_out(self):
        logo = [self.pic(n, (822, 29, 912, 58), stripe=0) for n in (1, 2, 3)]
        shot = self.pic(2, (46, 66, 777, 409), stripe=1)
        icon = self.pic(3, (214, 333, 263, 381), stripe=2)
        blank = convert.Picture(3, (10, 10, 300, 300), "", None, (290, 290))
        kept, logos, icons = convert.keep_pictures(logo + [shot, icon, blank], pages=4)
        self.assertEqual([shot], kept)
        self.assertEqual(logo, logos)
        self.assertEqual([icon, blank], icons)

    def test_a_shifted_logo_and_one_elsewhere_with_the_same_look_are_repeated(self):
        logo = [self.pic(1, (822.4, 29, 912.4, 58), stripe=0), self.pic(2, (825.1, 29, 915.1, 58), stripe=0),
                self.pic(3, (40, 480, 130, 509), stripe=0)]
        shots = [self.pic(n, (46 + 100 * n, 66, 600 + 100 * n, 409), stripe=s) for n, s in ((1, 1), (2, 2), (3, 3))]
        kept, logos, _ = convert.keep_pictures(logo + shots, pages=4)
        self.assertEqual(logo, logos)
        self.assertEqual(shots, kept)

    def test_a_picture_on_one_page_of_two_is_not_a_logo(self):
        shot = self.pic(1, (46, 66, 777, 409))
        self.assertEqual(([shot], [], []), convert.keep_pictures([shot], pages=2))

    def test_picture_lines_sit_where_the_picture_is_and_text_lines_do_not_change(self):
        top = Block(1, "heading", "Install", box=(40, 480, 600, 520))
        bullet = Block(1, "list", "Run samples", box=(600, 420, 900, 440))
        below = Block(1, "text", "Below the screenshot", box=(40, 20, 600, 40))
        tagged = [(top, False), (bullet, False), (below, False), (Block(1, "text", "trainer remark"), True)]
        shot = (self.pic(1, (46, 66, 777, 409), "Start [page]"), "d.pictures/page-0001-1.png")
        plain = convert.render({}, "page", 1, tagged)
        text = convert.render({}, "page", 1, tagged, [shot])
        self.assertIn('- Run samples\n\n![Start \\[page\\]](<d.pictures/page-0001-1.png>)\n\nBelow the screenshot', text)
        without = "\n\n".join(part for part in text.split("\n\n") if not part.startswith("!["))
        self.assertEqual(plain, without)

    def test_a_picture_between_list_items_follows_the_list(self):
        one = Block(1, "list", "One", box=(40, 480, 600, 500))
        two = Block(1, "list", "Two", box=(40, 300, 600, 320))
        after = Block(1, "text", "After", box=(40, 100, 600, 120))
        tagged = [(one, False), (two, False), (after, False)]
        shot = (self.pic(1, (600, 330, 900, 400)), "d.pictures/page-0001-1.png")
        text = convert.render({}, "page", 1, tagged, [shot])
        self.assertIn("- One\n- Two\n\n![](<d.pictures/page-0001-1.png>)\n\nAfter", text)
        self.assertEqual(convert.render({}, "page", 1, tagged), text.replace("\n\n![](<d.pictures/page-0001-1.png>)", ""))

    def test_written_pictures_replace_the_folder(self):
        from PIL import Image
        with tempfile.TemporaryDirectory() as d:
            folder = Path(d) / "deck.pictures"
            folder.mkdir()
            (folder / "page-0009-1.png").write_bytes(b"old")
            p = convert.Picture(2, None, "", Image.new("RGB", (100, 80)), (100, 80))
            written = convert.write_pictures(folder, "page", [p, p])
            self.assertEqual(["deck.pictures/page-0002-1.png", "deck.pictures/page-0002-2.png"], [w[1] for w in written])
            self.assertEqual(["page-0002-1.png", "page-0002-2.png"], sorted(f.name for f in folder.iterdir()))
            self.assertEqual([], convert.write_pictures(folder, "page", []))
            self.assertFalse(folder.exists())


class BlockCleanupTest(unittest.TestCase):
    def test_entities_decoded(self):
        self.assertEqual("Installation & dev <setup>", convert.clean(" Installation &amp; dev &lt;setup&gt; "))

    def test_printed_slide_number_dropped_but_other_numbers_kept(self):
        blocks = [Block(1, "text", "1"), Block(1, "text", "17"), Block(2, "list", "2")]
        self.assertEqual([Block(1, "text", "17"), Block(2, "list", "2")], convert.drop_slide_numbers(blocks))

    def test_code_reread_keeps_line_breaks_and_falls_back_when_box_is_empty(self):
        blocks = [Block(4, "code", "a(); // x b();", box=(1, 2, 3, 4)), Block(5, "code", "c();", box=(1, 2, 3, 4)),
                  Block(4, "text", "not code", box=(1, 2, 3, 4))]
        layer = {4: "a(); // x\r\nb();  \r\n", 5: "  \r\n"}
        out = convert.reread_code(blocks, lambda page, box: layer[page])
        self.assertEqual(["a(); // x\nb();", "c();", "not code"], [b.text for b in out])


class NotesTest(unittest.TestCase):
    NOTES = "API conventions\nInterface names\nILcd<Name>\nLcd - Luciad\nLightspeed names\nLightspeed -> GPU rendering"
    PLAIN = "API conventions\nInterface names\nILcd<Name>\nLightspeed names"

    def split(self, blocks):
        return convert.classify_blocks(blocks, {1: self.NOTES}, {1: self.PLAIN})

    def test_note_merged_into_a_slide_line_is_cut_out(self):
        tagged = self.split([Block(1, "list", "ILcd<Name> Lcd - Luciad")])
        self.assertEqual([(Block(1, "list", "ILcd<Name>"), False), (Block(1, "text", "Lcd - Luciad"), True)], tagged)

    def test_whole_note_line_is_a_note_even_when_its_first_word_is_on_the_slide(self):
        tagged = self.split([Block(1, "text", "Lightspeed -> GPU rendering")])
        self.assertEqual([(Block(1, "text", "Lightspeed -> GPU rendering"), True)], tagged)

    def test_slide_lines_stay_slide_content(self):
        blocks = [Block(1, "heading", "API conventions"), Block(1, "list", "Lightspeed names")]
        self.assertEqual([(b, False) for b in blocks], self.split(blocks))

    def test_slide_line_that_ends_with_a_note_line_stays_whole(self):
        notes = "Tool parses properties from config file\nUse add-on’s properties\nconfig file"
        plain = "Tool parses properties from config file\nUse add-on’s properties"
        blocks = [Block(1, "list", "Tool parses properties from config file"), Block(1, "list", "Use add-on's properties"),
                  Block(1, "text", "config file")]
        self.assertEqual([(blocks[0], False), (blocks[1], False), (blocks[2], True)],
                         convert.classify_blocks(blocks, {1: notes}, {1: plain}))

    def test_note_typed_over_a_code_block_moves_to_notes(self):
        notes = "addon.location = 1\naddon.title = My title\nthere are predefined locations"
        plain = "addon.location = 1\naddon.title = My title"
        code = Block(1, "code", "addon.location = 1\naddon.title = My title\nthere are predefined locations")
        self.assertEqual([(Block(1, "code", "addon.location = 1\naddon.title = My title"), False),
                          (Block(1, "text", "there are predefined locations"), True)],
                         convert.classify_blocks([code], {1: notes}, {1: plain}))

    def test_text_absent_from_plain_page_without_matching_line_is_a_note_but_code_and_tables_stay(self):
        blocks = [Block(1, "text", "remark only on notes page"), Block(1, "code", "int x = 二 1;"),
                  Block(1, "table", "| a | b |\n|---|---|\n| 1 | 2 |")]
        self.assertEqual([(blocks[0], True), (blocks[1], False), (blocks[2], False)], self.split(blocks))

    def test_short_note_inside_a_fragment_does_not_make_the_rest_slide_content(self):
        notes = "Use the util\nobject from prev slide true = keep focus? yes\ntrue"
        tagged = convert.classify_blocks([Block(1, "text", ": true = keep focus? yes")], {1: notes}, {1: "Use the util"})
        self.assertEqual([(Block(1, "text", ": true = keep focus? yes"), True)], tagged)

    def test_note_lines_no_block_carries_are_added_from_the_text_layer(self):
        tagged = convert.split_notes([Block(2, "heading", "Layer factory")],
                                     {2: "Layer factory\n- tells you if the model fits", 3: "Other\nlost note"},
                                     {2: "Layer factory", 3: "Other"})
        self.assertEqual([(Block(2, "heading", "Layer factory"), False),
                          (Block(2, "text", "- tells you if the model fits"), True),
                          (Block(3, "text", "lost note"), True)], tagged)

    def test_text_read_by_ocr_from_a_slide_image_stays_slide_content(self):
        blocks = [Block(1, "heading", "<<Interface>> ILcdModelDecoder", box=(0, 0, 9, 9)),
                  Block(1, "text", "typed remark", box=(10, 10, 19, 19))]
        layer = {(0, 0, 9, 9): "", (10, 10, 19, 19): "typed remark"}
        tagged = convert.classify_blocks(blocks, {1: "Title\ntyped remark"}, {1: "Title"},
                                         lambda page, box: layer[box])
        self.assertEqual([(blocks[0], False), (blocks[1], True)], tagged)

    def test_lines_on_half_the_pages_are_boilerplate_and_dropped(self):
        pages = ["Hexagon Confidential\nIntro", "Hexagon Confidential\nViews", "Layers"]
        keys = convert.boilerplate_keys(pages)
        self.assertEqual({"hexagonconfidential"}, keys)
        blocks = [Block(1, "text", "Hexagon Confidential - Hexagon Confidential 12"), Block(1, "text", "Hexagon views")]
        self.assertEqual([blocks[1]], convert.drop_boilerplate(blocks, keys))

    def test_block_of_plain_lines_in_another_order_stays_slide_content(self):
        plain = "Point src_dir to src code\n<zipfileset dir=x/>\nsrc_dir=src"
        block = Block(1, "list", "Point src_dir to src code src_dir=src")
        self.assertEqual([(block, False)], convert.classify_blocks([block], {1: plain + "\nremark"}, {1: plain}))
        self.assertEqual([(block, False)], convert.classify_blocks([block], {1: "other"}, {1: "other"}))

    def test_bullet_glyphs_and_curly_quotes_do_not_hide_slide_text(self):
        tagged = convert.classify_blocks([Block(1, "heading", "• TLspViewBuilder"), Block(1, "list", "add-on's view")],
                                     {1: " TLspViewBuilder\nadd-on’s view\nremark"},
                                     {1: " TLspViewBuilder\nadd-on’s view"})
        self.assertEqual([False, False], [is_note for _, is_note in tagged])


class InputTest(unittest.TestCase):
    def test_pairs_notes_with_plain_and_skips_plain_and_other_files(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in ["X (with notes).pdf", "X.pdf", "Y.pdf", "sub/S.pptx", "readme.txt"]:
                (root / name).parent.mkdir(parents=True, exist_ok=True)
                (root / name).write_bytes(b"x")
            plan = [(s.relative_to(root).as_posix(), b and b.name) for s, b in convert.plan_inputs(root)]
        self.assertEqual([("X (with notes).pdf", "X.pdf"), ("Y.pdf", None), ("sub/S.pptx", None)], plan)


class NetworkGuardTest(unittest.TestCase):
    def test_remote_connections_and_lookups_raise_loopback_works(self):
        with convert.network_blocked():
            with self.assertRaises(convert.NetworkBlocked):
                socket.create_connection(("example.com", 443), timeout=1)
            with self.assertRaises(convert.NetworkBlocked):
                socket.getaddrinfo("example.com", 443)
            with self.assertRaises(convert.NetworkBlocked):
                socket.socket().connect(("203.0.113.5", 80))
            a, b = socket.socketpair()
            a.sendall(b"ok")
            self.assertEqual(b"ok", b.recv(2))
            a.close(), b.close()
        socket.getaddrinfo("localhost", 80)  # restored afterwards


class RunTest(unittest.TestCase):
    def test_missing_models_converts_nothing_and_exits_2(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "in").mkdir()
            make_pptx(root / "in" / "S.pptx")
            err = io.StringIO()
            with contextlib.redirect_stderr(err):
                code = convert.run(root / "in", root / "out", root / "models")
            self.assertEqual(convert.EXIT_NO_MODELS, code)
            self.assertFalse((root / "out").exists())
            self.assertIn("download-models --models", err.getvalue())

    def test_pptx_converts_offline_reruns_unchanged_and_bad_file_is_isolated(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            models = fake_models(root / "models")
            (root / "in").mkdir()
            make_pptx(root / "in" / "S.pptx")
            (root / "in" / "Broken.pdf").write_bytes(b"%PDF-1.7 truncated")

            class Factory:
                def __call__(self, m):
                    real = pptx_converter(m)

                    class Wrapper:
                        def convert(self, source, **kwargs):
                            if source.suffix == ".pdf":
                                raise ValueError("cannot read PDF")
                            return real.convert(source, **kwargs)
                    return Wrapper()

            code = convert.run(root / "in", root / "out", models, converter_factory=Factory())
            self.assertEqual(convert.EXIT_FAILED, code)
            md = (root / "out" / "S.md").read_bytes()
            text = md.decode("utf-8")
            self.assertIn('sourceKind: "slide-deck"', text)
            self.assertIn('source: "S.pptx"', text)
            self.assertIn("## Creating a view", text)
            self.assertIn("Use TLspViewBuilder & friends", text)
            self.assertIn("<!-- slide: 1 -->", text)
            self.assertIn("<!-- slide: 2 -->", text)
            self.assertNotIn("<!-- image -->", text)
            self.assertNotIn(b"\r", md)
            report = json.loads((root / "out" / convert.REPORT_FILE).read_text(encoding="utf-8"))
            statuses = {f["source"]: f for f in report["files"]}
            self.assertEqual("FAILED", statuses["Broken.pdf"]["status"])
            self.assertIn("cannot read PDF", statuses["Broken.pdf"]["reason"])
            self.assertEqual("CONVERTED", statuses["S.pptx"]["status"])

            (root / "in" / "Broken.pdf").unlink()
            self.assertEqual(convert.EXIT_OK, convert.run(root / "in", root / "out", models,
                                                          converter_factory=lambda m: self.fail("must not convert")))
            self.assertEqual(md, (root / "out" / "S.md").read_bytes())
            report = json.loads((root / "out" / convert.REPORT_FILE).read_text(encoding="utf-8"))
            self.assertEqual([("S.pptx", "UNCHANGED")], [(f["source"], f["status"]) for f in report["files"]])

            # A changed worker reconverts instead of trusting the old output.
            (root / "out" / "S.md").write_bytes(md.replace(convert.worker_id().encode(), b"convert.py@sha256:old"))
            self.assertEqual(convert.EXIT_OK, convert.run(root / "in", root / "out", models,
                                                          converter_factory=pptx_converter))
            self.assertEqual(md, (root / "out" / "S.md").read_bytes())


class OutputSafetyTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.models = fake_models(self.root / "models")
        (self.root / "in").mkdir()
        make_pptx(self.root / "in" / "S.pptx")

    def tearDown(self):
        self.tmp.cleanup()

    def report(self):
        return json.loads((self.root / "out" / convert.REPORT_FILE).read_text(encoding="utf-8"))

    def test_two_sources_with_one_output_name_never_overwrite_each_other(self):
        (self.root / "in" / "S.pdf").write_bytes(b"%PDF-1.7 placeholder")

        class Factory:
            def __call__(self, m):
                real = pptx_converter(m)

                class Wrapper:
                    def convert(self, source, **kwargs):
                        if source.suffix == ".pdf":
                            raise ValueError("cannot read PDF")
                        return real.convert(source, **kwargs)
                return Wrapper()

        self.assertEqual(convert.EXIT_FAILED, convert.run(self.root / "in", self.root / "out", self.models,
                                                          converter_factory=Factory()))
        files = {f["source"]: f for f in self.report()["files"]}
        self.assertEqual("FAILED", files["S.pptx"]["status"])
        self.assertIn("already written for S.pdf", files["S.pptx"]["reason"])
        self.assertFalse((self.root / "out" / "S.md").exists())

    def test_interrupted_write_leaves_no_output_and_is_converted_next_time(self):
        real_replace = convert.os.replace

        def broken_replace(src, dst):
            raise OSError("disk full")
        convert.os.replace = broken_replace
        try:
            code = convert.run(self.root / "in", self.root / "out", self.models, converter_factory=pptx_converter)
        finally:
            convert.os.replace = real_replace
        self.assertEqual(convert.EXIT_FAILED, code)
        self.assertIn("disk full", self.report()["files"][0]["reason"])
        self.assertFalse((self.root / "out" / "S.md").exists())
        self.assertFalse((self.root / "out" / "S.md.tmp").exists())
        self.assertEqual(convert.EXIT_OK, convert.run(self.root / "in", self.root / "out", self.models,
                                                      converter_factory=pptx_converter))
        self.assertEqual("CONVERTED", self.report()["files"][0]["status"])

    def test_output_whose_source_is_gone_is_reported_stale_and_kept(self):
        convert.run(self.root / "in", self.root / "out", self.models, converter_factory=pptx_converter)
        (self.root / "in" / "S.pptx").rename(self.root / "in" / "T.pptx")
        (self.root / "out" / "notes.md").write_text("# not written by the worker\n", encoding="utf-8")
        self.assertEqual(convert.EXIT_OK, convert.run(self.root / "in", self.root / "out", self.models,
                                                      converter_factory=pptx_converter))
        self.assertEqual(["S.md"], self.report()["stale"])
        self.assertTrue((self.root / "out" / "S.md").exists())


@unittest.skipUnless(os.environ.get("DOCLING_MODELS"), "set DOCLING_MODELS to the downloaded models folder")
class PdfPairTest(unittest.TestCase):
    def test_page_count_mismatch_skips_the_notes_split_with_a_warning(self):
        import pypdfium2 as pdfium
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "in").mkdir()
            for name, pages in [("D (with notes).pdf", 2), ("D.pdf", 1)]:
                pdf = pdfium.PdfDocument.new()
                for _ in range(pages):
                    pdf.new_page(200, 200)
                pdf.save(str(root / "in" / name))
                pdf.close()
            code = convert.run(root / "in", root / "out", Path(os.environ["DOCLING_MODELS"]))
            self.assertEqual(convert.EXIT_OK, code)
            report = json.loads((root / "out" / convert.REPORT_FILE).read_text(encoding="utf-8"))
            self.assertEqual(["notes not split: 2 pages vs 1 in D.pdf"], report["files"][0]["warnings"])
            text = (root / "out" / "D (with notes).md").read_text(encoding="utf-8")
            for expected in ['source: "D (with notes).pdf"', 'sourceKind: "pdf"', 'notesBaseline: "D.pdf"',
                             "notesBaselineSha256: ", 'converter: "docling ', "worker: ", "models:",
                             "<!-- page: 1 -->", "<!-- page: 2 -->"]:
                self.assertIn(expected, text)
            self.assertEqual(convert.EXIT_OK, convert.run(root / "in", root / "out", Path(os.environ["DOCLING_MODELS"])))
            rerun = json.loads((root / "out" / convert.REPORT_FILE).read_text(encoding="utf-8"))["files"][0]
            self.assertEqual(("UNCHANGED", ["notes not split: 2 pages vs 1 in D.pdf"]), (rerun["status"], rerun["warnings"]))


if __name__ == "__main__":
    unittest.main()
