name: Build JAR
on:
  push:
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 21
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: current
      - name: Build
        working-directory: nrc-customizer
        run: gradle build --no-daemon
      - name: Diagnose API
        if: always()
        run: |
          JAR=$(for j in $(find ~/.gradle -name '*.jar' -size +5M 2>/dev/null); do unzip -l "$j" 2>/dev/null | grep -q 'client/renderer/rendertype/RenderTypes.class' && echo "$j" && break; done)
          echo "JAR=$JAR"
          javap -cp "$JAR" net.minecraft.client.renderer.rendertype.RenderTypes | grep -i -E 'Identifier|celestial|sky|sun'
          javap -cp "$JAR" net.minecraft.client.renderer.SkyRenderer
      - uses: actions/upload-artifact@v4
        with:
          name: nrc-customizer-jar
          path: nrc-customizer/build/libs/*[!s].jar
