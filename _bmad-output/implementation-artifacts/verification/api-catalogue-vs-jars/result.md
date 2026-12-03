# API catalogue compared with the SDK jars, 2026-12-03

Every API record in build `b-a8f8520e…` was compared with the LuciadLightspeed 2024.0.07 jars by reflection
(`export_catalogue.py`, then `java C.java <sdk>/lib`). Classes were loaded without running their initializers.
Matching uses the owner, member name and simple parameter types. Return types and modifiers were not compared.

| Catalogue records | 118,012 |
|---|---|
| Found in the jars | 117,286 |
| Not checked: their classes need JavaFX, which was not available | 720 |
| Inner-class constructors shown differently (implicit outer argument) | 5 |
| Parameter type shown differently (`TLcdVPFDatabaseTree#createGXYLayer`) | 1 |
| Named in the catalogue but absent from the jars | 0 found |

In the other direction (name and parameter count only), the jars hold 99,215 public and protected members of
documented types. All are in the catalogue except five inner-class constructors, the same five as above.
44 types could not be loaded. Every public class that loaded and is not in the catalogue is under `com.luciad.internal`.

## The check was right and the agent ignored it

In the labelling test, the app run asked `check_symbols` about `ILspLabelPlacer#invalidate(Object)` before writing
code. The answer was `UNKNOWN_IN_SCOPE`. The agent wrote `placer.invalidate("trafficLabels")` anyway and got its
only compile error. This is one run. The plugin skill says that not found is not proof that an API doesn't exist.
