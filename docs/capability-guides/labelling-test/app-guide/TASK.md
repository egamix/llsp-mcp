# Coding task

Write Java for a LuciadLightspeed 2024.0.07 Lightspeed view (AWT) that shows air traffic. Assume the Real-time Engine component is licensed. Provide one public class `TrafficLabels` in TrafficLabels.java (nested or extra classes are fine) with

    public static void install(ILspAWTView aView, ILcdModel aAirports, ILcdModel aTracks, ILcdModel aAirspaces)

It creates and adds three layers.

Data: airports are point ILcdDataObjects with properties NAME (String) and TRAFFIC (Integer, yearly movements). Tracks are point ILcdDataObjects with CALLSIGN (String), ALTITUDE (Double) and COMMENT (String, may be null); their position changes about ten times a second, ALTITUDE and COMMENT change rarely. Airspaces are extruded shapes that you fill semi-transparently.

Requirements:
1. Airport labels show NAME and never overlap each other. When there is no room, busier airports keep their label.
2. Each track has a small circle icon, a data block label with two lines (callsign, altitude) and, only when COMMENT is set, a smaller comment label that stays attached to the data block and follows it, also when the user moves the data block.
3. Track labels do not hide or move airport labels.
4. Data blocks move smoothly with their tracks and avoid each other and the track icons. A data block is never dropped, however crowded the view gets.
5. A line connects each data block to its track.
6. Zooming in or out does not make data blocks jump to a different side or offset.
7. The user can drag a data block, and it stays where the user put it relative to the track.
8. Track labels appear and disappear immediately, without fading. They are not shown when the map is zoomed out beyond 1:5,000,000.
9. In 3D, track labels stay fully readable in front of the semi-transparent airspaces.
10. Selected tracks have a different label text color.
11. The label shows the new text when ALTITUDE or COMMENT changes.

It must compile with no errors using exactly:
    javac -proc:none -cp "D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07/lib/*" -d classes *.java
Runtime cannot be tested: the development license has expired. Do not try to run it or bypass the license.

Work only in your output folder. Do not browse the web. When finished, write result.md: which Luciad classes you relied on for each requirement, where you verified them, and anything you could not verify.

Luciad evidence: use the luciad MCP tools only (search_knowledge, get_record, resolve_symbol, get_relationships, check_symbols; contractVersion "read-tools/3"). They cover Javadoc, articles and samples. Do not read or search the installed SDK documentation, articles, samples or jars on disk, except that javac may use the lib folder.
In addition, D:/tmp/label-test/app-guide/guide.md is a guide on labelling. Read it first, then use the MCP tools for anything else you need. Paths in the guide are citations; do not open them on disk.
Use only the folder D:/tmp/label-test/app-guide for your files. Do not look in any other folder under D:/tmp or D:/workspace.
