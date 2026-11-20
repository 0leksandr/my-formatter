# My Formatter

Display-only formatting of Go and PHP code: it changes how the code looks, not the text. For now it aligns Go and PHP parameters, like gofmt aligns struct fields, and right-aligns the operators of consecutive single-line assignments (`=`, `:=`, `+=`, `.=`, ...). More formatting will follow.

Two independent tools:

- **JetBrains plugin**: invisible inline inlays in the editor and in side-by-side diff viewers.
- **Userscript**: the same for GitLab merge request diffs.

## Install the JetBrains plugin

Requires an IDE 2026.2 or newer with the Go plugin (GoLand, or another IDE with the Go plugin installed) and/or the PHP plugin (PhpStorm, or another IDE with the PHP plugin installed). Without either, the plugin does nothing.

1. **Settings → Plugins → ⚙ → Manage Plugin Repositories...** and add the address of [`updatePlugins.xml`](../../releases/latest/download/updatePlugins.xml) (copy the link address).
2. On the **Marketplace** tab search for **My Formatter** and install it.

Options are under **Settings → Tools → My Formatter**.

## Install the GitLab userscript

1. Install a userscript manager, e.g. [Tampermonkey](https://www.tampermonkey.net/) or Violentmonkey.
2. Open [`my-formatter.user.js`](../../releases/latest/download/my-formatter.user.js) and confirm the install.

It runs on `https://gitlab.*/*/-/merge_requests/*`.
