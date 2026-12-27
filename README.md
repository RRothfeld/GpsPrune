# GpsPrune (Fork: Seconds per Image Autoplay)

This repository is a fork of the upstream open-source project **[activityworkshop/GpsPrune](https://github.com/activityworkshop/GpsPrune)** (based on version 27.1, licensed under the GNU GPL; upstream homepage: https://gpsprune.activityworkshop.net).

## Changes Compared to Upstream

- **Seconds per image in Autoplay (`View → Autoplay track` / `Ansicht → Track abspielen`):**
  - Replaces the total playback duration field with a **Seconds per image** (`Sekunden je Bild`) input field (default `2.0` s, supports decimal values such as `0.5` or `1.5`).
  - Without timestamps, each photo/point is displayed for the configured number of seconds before advancing to the next one.
  - With **Use point timestamps** (`Zeitstempeln verwenden`) enabled, relative timestamp spacing is preserved and normalized so the average interval per image/point matches the configured value.
  - Enables autoplay for tracks/photo lists starting from 2 points (previously required more than 3 points).
  - Interrupts the playback thread immediately on pause, rewind, or closing the dialog, and adds bounds safety in `PointList`.
  - Adds English, German (`de`), and Swiss German (`de_CH`) dialog labels and unit tests (`test/tim/prune/function/autoplay/AutoplayFunctionTest.java`).

## Building an Executable JAR

Requires JDK 21+ and the Java3D compile-time libraries (`vecmath`, `j3dcore`, `j3dutils`). See [`buildtools/howtobuild.txt`](buildtools/howtobuild.txt) or run `sh buildtools/build.sh`.

---

## Original GpsPrune README

GpsPrune is a map-based application for viewing, editing and converting coordinate data from GPS systems.

It's a cross-platform java application, and its home page is at https://gpsprune.activityworkshop.net .

Here on github you'll find all the sources from version 1 to the current version 27.1, and bug reports and suggestions in the form of "Issues".

In the wiki at https://github.com/activityworkshop/GpsPrune/wiki there's the beginning of a translation effort for anyone to contribute.
Currently just a few of the missing texts are online, to see whether it's a workable idea or not.  Please help with these if you can.
Or if you prefer, contributions to the translations can be made using the Translatinator at the GpsPrune home page.
