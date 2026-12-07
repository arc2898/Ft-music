<div align="center">

<img src="https://github.com/arc2898/Ft-music/blob/main/desktop/packaging/icons/AppIcon.png" alt="FT-music App Icon" width="128" height="128" />

FT-music

A Community-Built Music Player Fork — Android & Desktop

![Platform](https://img.shields.io/badge/Platform-Android%20%7C%20Desktop-3DDC84?logo=android&logoColor=white) ![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white) ![License](https://img.shields.io/badge/License-GPL--3.0-blue) ![Open Source](https://img.shields.io/badge/Open%20Source-GitHub-181717?logo=github) ![Version](https://img.shields.io/badge/Version-1.1.2-orange)

Built by arc2898, on top of OpenTune.

</div>

Overview
FT-music is an open-source community fork of OpenTune, customized with its own identity, branding, and native application improvements.

Built on the upstream OpenTune foundation, FT-music introduces customized Android and Desktop branding, selectable Android launcher-icon styles, and improved download connectivity defaults.

The project preserves the upstream GPL-3.0 licensing, copyright notices, and third-party acknowledgements while maintaining its own independent development identity.

FT-music is an independent community fork. It is not an official OpenTune release.
Screenshots
Explore the FT-music application interface.

<div align="center">

<table>
<tr>
<td align="center" width="33%">
<img src="docs/screenshots/01-player.jpg" width="100%" alt="FT-music Player"/>
<br/>
<b>01 · Player</b>
</td>
<td align="center" width="33%">
<img src="docs/screenshots/02-lyrics.jpg" width="100%" alt="FT-music Lyrics"/>
<br/>
<b>02 · Lyrics</b>
</td>
<td align="center" width="33%">
<img src="docs/screenshots/03-explore.jpg" width="100%" alt="FT-music Explore"/>
<br/>
<b>03 · Explore</b>
</td>
</tr>
<tr>
<td align="center" width="33%">
<img src="docs/screenshots/04-radio.jpg" width="100%" alt="FT-music Radio"/>
<br/>
<b>04 · Radio</b>
</td>
<td align="center" width="33%">
<img src="docs/screenshots/05-together.jpg" width="100%" alt="FT-music Together"/>
<br/>
<b>05 · Together</b>
</td>
<td align="center" width="33%">
<img src="docs/screenshots/06-podcasts.jpg" width="100%" alt="FT-music Podcasts"/>
<br/>
<b>06 · Podcasts</b>
</td>
</tr>
</table>

</div>

### Key Features
1. Custom FT-music Branding
Independent FT-music identity across Android and Desktop applications.
Customized application branding and About information.
Package metadata identifies FT-music and its developer.
Maintains separation from official OpenTune releases.
2. Android Launcher Customization
Multiple selectable launcher-icon styles.
Circle launcher icon.
Diamond launcher icon.
Hexagon launcher icon.
3. Improved Download Connectivity
Mobile-data downloads enabled by default.
Wi-Fi-only download preference remains available.
Existing installations migrate once to the updated default.
Previously queued downloads are re-enqueued during migration.
4. Android & Desktop Builds
Customized native Android application.
Desktop Debian package generation.
Separate native application branding.
Gradle-based build system.
5. Open-Source Foundation
Based on the original OpenTune project.
Retains upstream copyright and licensing requirements.
Includes third-party licensing acknowledgements.
Community-maintained modifications.
Platform & Application Information

--- 

Property	Details
Project	FT-music
Original Project	OpenTune
Developer	arc2898
Android Package	com.ftmusic.player.preview
Preview Version	1.1.2
Version Code	49
Language	Kotlin
Build System	Gradle
License	GNU GPL v3.0
Supported Platforms

---

### Platform	Availability

Android	Debug APK
Linux Desktop	Debian packages
Browser	Upstream player and extension

### How FT-music Works
1. Upstream OpenTune Foundation
FT-music builds upon the existing OpenTune codebase.

Preserves the upstream project foundation.
Introduces independent FT-music modifications.
Retains applicable upstream copyright notices.
Maintains third-party license acknowledgements.
2. Native Application Customization
The Android and Desktop native applications receive FT-music-specific customization.

Application branding and identity.
Customized About information.
Updated native application metadata.
Independent Android package identification.
3. Android Download Preference Migration
FT-music updates the default download connectivity behavior.


### Setting	Behavior
Default Download	Mobile data allowed
Wi-Fi-only	Available as a setting
Existing Installations	One-time preference migration
Queued Downloads	Re-enqueued during migration
4. Browser Application
The browser player and extension are retained from the upstream OpenTune project.

---

The native-app branding and customization described in this README do not imply equivalent browser-side modifications.

### Building From Source
FT-music uses Gradle to build its Android and Desktop applications.

### Requirements
JDK 21
Android SDK Platform 37
Gradle Wrapper
Android Studio (optional)
1. Clone Repository

bash
git clone https://github.com/arc2898/Ft-music.git

cd Ft-music
2. Build Android
<details>
<summary><b>Run Android unit tests</b></summary>


bash
./gradlew :app:testDebugUnitTest
</details>

<details>
<summary><b>Generate Android Debug APK</b></summary>


bash
./gradlew :app:assembleDebug
Output directory:


text
app/build/outputs/apk/
</details>

3. Build Desktop Debian Packages
<details>
<summary><b>Generate Debian package</b></summary>


bash
./gradlew :desktop:packageDeb
</details>

<details>
<summary><b>Generate Release Debian package</b></summary>


bash
./gradlew :desktop:packageReleaseDeb
Output directory:


text
desktop/build/compose/binaries/main/deb/
</details>

For additional build information, see docs/building.md.

Privacy, Licensing & Copyright
FT-music is a community fork distributed under the GNU General Public License v3.0.

Upstream OpenTune copyright and licensing are retained.
FT-music modifications are included in the source archive.
Third-party components remain subject to their respective licenses.
Redistribution must comply with GPL-3.0 and applicable third-party licensing requirements.
Important: FT-music is not affiliated with or an official release of OpenTune.

License & Notices
GNU General Public License v3.0
Third-Party Notices
Original OpenTune Repository
Project Links

Resource	Link
Source Code	GitHub Repository
Original Project	OpenTune
Developer	arc2898
Build Documentation	docs/building.md
<div align="center">

FT-music
An independent community fork of OpenTune.

Built with ❤️ by arc2898

![GitHub](https://img.shields.io/badge/GitHub-FT--music-181717?logo=github) ![License](https://img.shields.io/badge/License-GPL--3.0-blue)

</div>
