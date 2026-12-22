# CUTLINE · Third-party notices

这里列出游戏使用的第三方程序库、字体、原始代码来源和随包许可。Windows 便携版还在 `runtime/legal` 中保留了 Java 运行时的各模块声明。

The [Windows x64 inventory](windows-x64.sha256) lists the 20 third-party runtime JARs by filename and SHA-256. Each matched the corresponding Maven Central download byte for byte. It covers the two libGDX desktop native archives and the six LWJGL Windows x64 native archives. The Gradle development distribution also resolves native libraries for other operating systems. The Gradle wrapper and the asset production tools are development tools.

The [classroom inventory](classroom.sha256) lists all 56 JARs in the editable offline source package. They matched the published Maven Central files byte for byte. The additional files are LWJGL native modules for other platforms. The classroom copy relies on the student's JDK.

## Game framework

| Component | Origin and attribution | Bundled text |
| --- | --- | --- |
| libGDX 1.14.2 | [Core, desktop backend, FreeType integration and desktop natives](https://github.com/libgdx/libgdx/tree/1.14.2) by the [libGDX authors](libgdx/AUTHORS.txt) and contributors | [Apache 2.0](libgdx/Apache-2.0.txt) |
| gdx-jnigen-loader 2.5.2 | [Native loader](https://github.com/libgdx/gdx-jnigen/tree/2.5.2) | [Apache 2.0](libgdx/Apache-2.0.txt) |
| Embedded code in libGDX | Notices from the [core](https://repo.maven.apache.org/maven2/com/badlogicgames/gdx/gdx/1.14.2/gdx-1.14.2-sources.jar) and [backend](https://repo.maven.apache.org/maven2/com/badlogicgames/gdx/gdx-backend-lwjgl3/1.14.2/gdx-backend-lwjgl3-1.14.2-sources.jar) source archives cover BitmapFont, DistanceFieldFont, Stack, AtomicQueue, Base64Coder, Sync and OggInputStream | [Individual notices](libgdx/Embedded.txt) |

The Apache-licensed code includes Android Open Source Project contributions © 2008 and 2013–2015, [ETC1 code](https://github.com/libgdx/libgdx/blob/1.14.2/gdx/jni/etc1/etc1_utils.cpp) © 2009 Google Inc. and [gdx2d](https://github.com/libgdx/libgdx/blob/1.14.2/gdx/jni/gdx2d/gdx2d.c) © 2010 Mario Zechner and Nathan Sweet. Base64Coder by Christian d’Heureuse is used under its Apache 2.0 option.

## Fonts and rendering

Portions of this software are copyright © 1996–2024 The FreeType Project ([www.freetype.org](https://freetype.org/)). All rights reserved.

libGDX pins [FreeType 2.13.3](https://github.com/freetype/freetype/tree/42608f77f20749dd6ddc9e0536788eaad70ea4b5). This package uses the [FreeType License](freetype/FTL.txt). [Additional notices](freetype/Embedded.txt) follow the [upstream license index](https://github.com/freetype/freetype/blob/42608f77f20749dd6ddc9e0536788eaad70ea4b5/LICENSE.TXT), including the BDF and PCF drivers, fthash, zlib and the HarfBuzz-derived adapter.

Each of the following font families is distributed under the [SIL Open Font License 1.1](https://openfontlicense.org/open-font-license-official-text/).

| Family and source | Game resource | Copyright and license |
| --- | --- | --- |
| [Anton](https://github.com/google/fonts/tree/main/ofl/anton) | `Anton-Regular.ttf` | [Anton Project Authors](fonts/anton-OFL.txt) |
| [Barlow Condensed](https://github.com/google/fonts/tree/main/ofl/barlowcondensed) | `BarlowCondensed-BoldItalic.ttf` | [Barlow Project Authors](fonts/barlowcondensed-OFL.txt) |
| [Space Mono](https://github.com/google/fonts/tree/main/ofl/spacemono) | `SpaceMono-Bold.ttf` | [Space Mono Project Authors](fonts/spacemono-OFL.txt) |
| [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc) | `NotoSansSC.ttf`, a static subset at weight 730 | [Adobe](fonts/notosanssc-OFL.txt) |

The [Noto Sans SC variable source](https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssc/NotoSansSC%5Bwght%5D.ttf) used for the subset has SHA-256 `a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da`. The game repository includes the subset builder at `tools/build_font.py`. The set of retained glyphs follows the game text.

The libGDX JAR also contains its own [Liberation Sans bitmap fallback](https://github.com/libgdx/libgdx/blob/1.14.2/gdx/src/com/badlogic/gdx/graphics/g2d/BitmapFont.java) in `lsans-15.fnt` and `lsans-15.png`. See the [Liberation Fonts notice](fonts/liberation-OFL.txt) from [Liberation Fonts](https://github.com/liberationfonts/liberation-fonts/blob/2.1.5/LICENSE).

## Desktop bindings

[LWJGL 3.3.3](https://github.com/LWJGL/lwjgl3/tree/3.3.3) supplies the core, GLFW, jemalloc, OpenAL, OpenGL and stb bindings and their native modules. The [LWJGL license](lwjgl/LWJGL.txt) is BSD 3-Clause. The links below identify the corresponding upstream notices in the tagged distribution.

| Native component | Bundled text |
| --- | --- |
| [libffi](https://github.com/LWJGL/lwjgl3/blob/3.3.3/modules/lwjgl/core/libffi_license.txt) | [libffi](lwjgl/libffi.txt) |
| [GLFW](https://github.com/LWJGL/lwjgl3/blob/3.3.3/modules/lwjgl/glfw/glfw_license.txt) | [GLFW](lwjgl/GLFW.txt) |
| [jemalloc](https://github.com/LWJGL/lwjgl3/blob/3.3.3/modules/lwjgl/jemalloc/jemalloc_license.txt) | [jemalloc](lwjgl/jemalloc.txt) |
| [OpenGL registry material](https://github.com/LWJGL/lwjgl3/blob/3.3.3/modules/lwjgl/opengl/khronos_license.txt) | [Khronos Group](lwjgl/Khronos.txt) |
| [stb libraries](https://github.com/LWJGL/lwjgl3/tree/3.3.3/modules/lwjgl/stb/src/main/c) and [libGDX’s stb_image](https://github.com/libgdx/libgdx/blob/1.14.2/gdx/jni/gdx2d/stb_image.h) | [Sean Barrett and contributors](stb.txt), MIT option from [stb](https://github.com/nothings/stb/blob/aae9fee018211439eec93986e4dd2d9201e9b82c/LICENSE) |
| [liburing](https://github.com/LWJGL/lwjgl3/blob/3.3.3/modules/lwjgl/core/liburing_license.txt), Linux support in the development distribution | [liburing](lwjgl/liburing.txt) |

## Audio

The applicable [GNU Library General Public License 2.0](audio/LGPL-2.0.txt) and [GNU Lesser General Public License 2.1](audio/LGPL-2.1.txt) texts are included. These libraries are supplied without warranty. The game uses separate unmodified library JARs, so a compatible replacement can be installed in the application's library directory.

| Component | Origin and license | Source download |
| --- | --- | --- |
| OpenAL Soft 1.23.1 | [LWJGL release record](https://github.com/LWJGL/lwjgl3/blob/3.3.3/doc/notes/3.3.3.md). [OpenAL Soft](https://github.com/kcat/openal-soft/tree/1.23.1) © 1999–2007 by the OpenAL authors and subsequent contributors. GNU Library GPL 2.0 or later. | [OpenAL Soft 1.23.1 source archive](https://github.com/kcat/openal-soft/archive/refs/tags/1.23.1.tar.gz) |
| JLayer 1.0.1-gdx | libGDX’s fork of JavaZoom’s JLayer, with earlier contributions © 1993–1994 Tobias Bading and © 1991 MPEG/audio software simulation group. The [Maven package](https://repo.maven.apache.org/maven2/com/badlogicgames/jlayer/jlayer/1.0.1-gdx/jlayer-1.0.1-gdx.pom) specifies LGPL 2.1. | [JLayer source JAR](https://repo.maven.apache.org/maven2/com/badlogicgames/jlayer/jlayer/1.0.1-gdx/jlayer-1.0.1-gdx-sources.jar) |
| JOrbis 0.0.17 including Jogg | [JOrbis](https://repo.maven.apache.org/maven2/org/jcraft/jorbis/0.0.17/jorbis-0.0.17.pom) © 2000 ymnk, JCraft, Inc. GNU Library GPL 2.0 or later. | [JOrbis source JAR](https://repo.maven.apache.org/maven2/org/jcraft/jorbis/0.0.17/jorbis-0.0.17-sources.jar) |

[OpenAL Soft’s default spatial audio data](https://github.com/kcat/openal-soft/blob/1.23.1/docs/hrtf.txt) draws on Bill Gardner and Keith Martin, [*HRTF Measurements of a KEMAR Dummy-Head Microphone*](https://sound.media.mit.edu/resources/KEMAR.html), © 1994 MIT Media Laboratory.

## Java runtime in the Windows package

The portable Windows image includes a reduced Java runtime built from [Eclipse Temurin 21.0.12.1+1](https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.12.1%2B1). See `runtime/release` for the build and module list and `runtime/legal` for the module-specific copyright, GPLv2, Classpath Exception and third-party notices. The [corresponding JDK source archive](https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.12.1%2B1/OpenJDK21U-jdk-sources_21.0.12.1_1.tar.gz) has SHA-256 `573057d03584ae793fb7ec9a14c76d826d9187a53efeefd99da47403a5308234`. A build made with another JDK carries that build's own release metadata and legal files.
