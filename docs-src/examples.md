# Examples

Complete applications live in the `examples/` directory of the repository. Each is a small Maven module with tests; run one with `mvn -pl examples/counter -am exec:java` style invocation from the repository root, or from your IDE.

## sysmon

A system monitor with real OS and JVM metrics: progress bar meters, a CPU history sparkline drawn on `Canvas`, and a selectable process `Table`, refreshed on a tick.

![sysmon example](assets/sysmon.png)

## logviewer

Level `Tabs`, live search with `TextInput`, per-level colors, scrollable selection and a detail `Modal` on Enter.

![logviewer example](assets/logviewer.png)

## The rest of the set

| Example | Shows |
|---|---|
| `counter` | The smallest useful app: model, keys, quit, help footer |
| `dashboard` | Panel layout with border titles and focus |
| `filebrowser` | `List` navigation over a real directory tree |
| `todo` | `TextInput` plus list state, add and complete items |
| `spinner` | Tick-driven animation with `Spinner` |
| `sysmon` | Metrics, `Canvas` sparkline, process table |
| `logviewer` | Tabs, search, modal detail |

A scaffold project is also included so a new application starts from a working `pom.xml` and `main` instead of a blank directory.
