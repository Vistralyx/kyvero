# Versions and local SDK

Use the 0.1.1 SDK tagged for the exact Minecraft target. Confirm in the release build and test report which Core and SDK artifacts are present and what was checked in Minecraft. The setup table records configured dependency pins.

| Minecraft | JDK / class major | Loader | Fabric API | SDK version |
| --- | --- | --- | --- | --- |
| `1.21.11` | Java 21 / 65 | `0.18.6` | `0.141.7+1.21.11` | `0.1.1-mc1.21.11` |
| `26.1` | Java 25 / 69 | `0.18.6` | `0.145.1+26.1` | `0.1.1-mc26.1` |
| `26.2` | Java 25 / 69 | `0.19.3` | `0.161.1+26.2` | `0.1.1-mc26.2` |
| `26.3` | Java 25 / 69 | `0.19.5` | `0.169.0+26.3` | `0.1.1-mc26.3` |

The artifact coordinate is `dev.kyvero:kyvero-api:<SDK version>`. Configure it as `compileOnly`. Core supplies the runtime classes. Keep the exact Minecraft release, Fabric Loader, Fabric API, Java and Core declarations in `fabric.mod.json`. The 0.1.1 provider uses API 0.1.1 and requires a Core within `>=0.1.1 <0.2.0`; later preview versions must be checked against their documented API range. Fabric can reject an incompatible dependency before a KYVERO screen is available.

Core 0.1.1 accepts API 0.1.0 providers. Choose a lower Core requirement only if your add-on compiles and runs against that older API without the new HUD, selector or collaboration calls.

The wrapper selects the Loom plugin and mappings from the template's target table. The 1.21.11 game uses official Mojang mappings in development and a remapped release artifact. Games from 26.1 expose their official names directly. Build separately per target even if the add-on only imports the KYVERO API. Keep GLFW and SDL details, and OpenGL and Vulkan rendering details, out of add-ons that only need the shared services. [Fabric 1.21.11](https://www.fabricmc.net/2025/12/05/12111.html) · [Fabric 26.1](https://fabricmc.net/2026/03/14/261.html) · [Fabric 26.2](https://fabricmc.net/2026/06/15/262.html) · [Fabric 26.3](https://fabricmc.net/2026/09/15/263.html)
