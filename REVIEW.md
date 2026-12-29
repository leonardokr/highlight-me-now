# Review after compatibility upgrade

Upgrade commit: `47ae064`.

## Findings

- **High ? editor lifecycle:** `HighlightEditorListener.kt:24` registers a document listener that captures the editor and is never removed. When split editors share a document, closing one leaves its listener active; subsequent edits can access the disposed editor and retain it in memory. Store and remove the listener in `editorReleased`, and test closing one of two editors sharing a document.
- **Medium ? settings refresh:** `HighlightSettingsConfigurable.kt:87` only writes settings. Existing editors keep old highlights until their document changes. Refresh open editors on Apply, including removing highlights when all patterns are removed.
- **Medium ? UI responsiveness:** `HighlightEditorListener.kt:24` synchronously rescans the whole document, recompiles every regex, and recreates all highlights for every edit. Large files and expensive user regexes can freeze typing. Cache compiled patterns and introduce cancellable/debounced processing with a document version check before applying results.
- **Medium ? uncommitted table edits:** `HighlightSettingsConfigurable.kt:87` copies the table model without stopping its active cell editor. Applying while a regex or color cell is still being edited can save the old value. Commit the cell edit before reading the model and cover that interaction.
- **Coverage:** existing tests exercise state and Kotlin regex matching, but do not exercise the registered editor listener, markup ranges, disposal, or applying settings. Add integration coverage for those behaviors.

## Validation

- Gradle 9.3.0 starts successfully on JDK 21; Kotlin build script configuration succeeds after updating the verifier DSL.
- `test buildPlugin verifyPlugin` was interrupted during SDK preparation because C: free space fell from about 8 GB to about 2 GB. Tests, packaging, and binary compatibility are **not confirmed**.
- The declared compatibility range is 243?263, with IDEA 2026.3.2 configured as the verifier target. Other products require explicit product verification.
- After making sufficient disk space available, run `./gradlew test buildPlugin verifyPlugin`. SDK downloads and partial extraction remain in the local Gradle cache.
