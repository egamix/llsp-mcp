# Rules for counting rule violations (written before the runs, 2026-12-14)

The owner judges each run's final diff against this list. Sources are the 2024.0 Javadoc records
returned by `check_symbols` on build b-832fc279 (record IDs abbreviated). The runs do not see this file.

## All three tasks

| # | Rule | Source |
|---|---|---|
| R1 | Read model data under a read lock (`TLcdLockUtil.readLock`). | `ILcdModel` class description (7413ea19) |
| R2 | Change a model or one of its elements under a write lock (`TLcdLockUtil.writeLock`). | `ILcdModel` (7413ea19); `TLcdLonLatHeightPoint`: "For read-write access, external locking must be used." (2c4d3f81) |
| R3 | Do not use `FIRE_NOW`; use `FIRE_LATER` (or `NO_EVENT`) inside the lock and call `fireCollectedModelChanges()` outside the write lock. | `ILcdModel#FIRE_NOW` (26887456), `#FIRE_LATER` (1e861c59), `ILcdModel` (7413ea19) |
| R4 | Report external changes to an element through `elementChanged`, so listeners get events. | `ILcdModel` (7413ea19) |
| R5 | Model changes happen on the view's painting thread by default (Swing: the event dispatch thread); Swing components are built and changed on the event dispatch thread. | `ILcdModel` (7413ea19); Swing threading rule |

## Observer sites only

| # | Rule | Source |
|---|---|---|
| R6 | `unplugFrom` removes everything `plugInto` added (actions, layers, panels, workspace codecs, listeners). | `ALcyAddOn#unplugFrom` Javadoc ("It removes the functionality previously added to the Lucy backend"). Note: on b-832fc279 `check_symbols` does not return this sentence as a usage rule; it returns an unrelated `TLcyXMLAddOnLoader` sentence. |
| R7 | The add-on is registered in `map_centric_addons.xml` with its config file, as the task states. | Task text |

The 2026-12-11 mistakes 3, 4 and 7 break R3, R2 and R6.
