# Third-party notices

Badlion Screenshot COPY fix is licensed under GPL-3.0. Its release artifact contains the following
third-party component:

| Component | Version | License | Use |
| --- | --- | --- | --- |
| ASM | 9.7.1 | BSD-3-Clause | Bytecode transformation; bundled and relocated to `com.xelun.shaded.asm` in the release JAR |

The ASM notice is reproduced in [licenses/ASM-BSD-3-Clause.txt](licenses/ASM-BSD-3-Clause.txt).

The source build also uses JUnit 4.13.2 (test-only, not packed into the plugin JAR) and the Gradle
wrapper (build tooling, not packed into the plugin JAR).
