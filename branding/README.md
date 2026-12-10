# KYVERO Branding

The 0.1.2 menu pairs cyan `#39C9F5` with deep navy `#07121D`, based on the blue KYVERO wordmark supplied by the project owner. Midnight uses a lighter cyan accent, and Light uses a darker blue accent against pale surfaces. The artwork collection includes the angular K monogram and a Preset variant with a small plus. The SVG masters contain their original path geometry, with wordmark variants for light and dark surfaces.

| Files | Use | Alt text · Deutsch / English |
| --- | --- | --- |
| `kyvero-mod-icon.png` in the branding ZIP and `core/src/main/resources/assets/kyvero/mod-icon.png` in source | KYVERO Core Fabric mod icon provided by the project owner | Blauer KYVERO-Schriftzug auf einem Farbverlauf, darunter „Your mods. Your menu.“ / Blue KYVERO wordmark on a gradient with the tagline “Your mods. Your menu.” |
| `kyvero-core-icon.svg`, `kyvero-core-icon-{64,128,256,512,1024}.png` | Core monogram and transparent PNG series | Cyanfarbenes K auf einer abgerundeten dunkelblauen Kachel. / Cyan K on a rounded navy tile. |
| `kyvero-preset-icon.svg`, `kyvero-preset-icon-{64,128,256,512,1024}.png` | Preset icon and transparent PNG series | Eisblaues K mit Plus auf einer abgerundeten Kachel. / Ice blue K and plus on a rounded tile. |
| `kyvero-wordmark-on-{light,dark}.{svg,png}` | Core wordmark | Geometrische KYVERO-Wortmarke. / Geometric KYVERO wordmark. |
| `kyvero-preset-wordmark-on-{light,dark}.{svg,png}` | Preset wordmark | KYVERO-Wortmarke mit dem Zusatz Preset. / KYVERO wordmark with the Preset label. |
| `github-readme-banner.{svg,png}` | Optional README banner, 1600 × 480 | KYVERO-Wortmarke und cyanfarbenes K auf Dunkelblau. / KYVERO wordmark and cyan K on navy. |
| `github-social-preview.{svg,png}` | Alternate GitHub social preview, 1280 × 640 | KYVERO mit cyanfarbenem K und dem Claim „Deine Mods. Dein Menü.“ / KYVERO and a cyan K with the tagline “Deine Mods. Dein Menü.” |
| `kyvero-project-cover.{svg,png}` | Project cover, 1920 × 1080 | Cyanfarbenes KYVERO-Zeichen mit konzentrischen Linien auf Dunkelblau. / Cyan KYVERO mark surrounded by concentric lines on navy. |

The social preview PNG fits GitHub's 1280 × 640 recommendation and stays below 1 MB. Modrinth documents a 5 MiB gallery limit and announced a 512 KiB project-icon limit, while its icon API reference still cites the older 256 KiB figure. The 512 px icon exports are below both limits. Use these brand illustrations locally or on GitHub. See the [release notes](../release/README.md) for Modrinth's rules on AI-generated imagery. [GitHub social preview](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/customizing-your-repositorys-social-media-preview) · [Modrinth gallery](https://docs.modrinth.com/api/operations/addgalleryimage/) · [Modrinth icon limit update](https://modrinth.com/news/changelog/web/1790155862)

## Runtime gallery

These are captures from real Minecraft 0.1.2 test sessions. The smaller window is 640 × 420 pixels at Minecraft GUI scale 2.

| Capture | Content |
| --- | --- |
| [Empty module screen](gallery/menu-empty.png) | Core by itself with cyan and blue controls and the supplied mod icon. |
| [Module screen](gallery/menu-preset.png) | The optional Preset module, with a description, toggle and action controls. |
| [Appearance](gallery/menu-appearance.png) | The theme, shape and scale controls. |
| [HUD editor](gallery/hud-editor.png) | The movable Preset widget on the in-game edit grid. |
| [Item picker](gallery/menu-item-picker.png) | Minecraft items shown inside a searchable addon setting. |

## Re-export

Edit an SVG directly using a vector editor. To regenerate all masters from their geometry definitions, run `node branding/create-art.mjs` at the repository root. To render all PNG sizes and copy the in-game icon assets, install `@resvg/resvg-js@2.6.2` in a tooling directory and pass the absolute path of that module's directory as the first argument. The `branding` folder contains the editable sources and all final exports and requires no tooling at runtime.

The original art and its exports are covered by the repository's [MIT license](../LICENSE). No separate font files are included. [License notes](../docs/licenses.md)
