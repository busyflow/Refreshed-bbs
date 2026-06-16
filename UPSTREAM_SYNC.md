# BBS FS Upstream Sync Notes

Use this file when pulling new features from `Wemppy4/bbs-fs` into this port.

## Current Paths

- Your port: `G:\Other computers\My Computer\codex\bbs-mod-1.20.1-ported`
- Old upstream base used for comparisons: `G:\Other computers\My Computer\codex\bbs-fs-1.20.1`
- Upstream repo: `https://github.com/Wemppy4/bbs-fs`
- Target branch/version: Minecraft `1.20.1`, Fabric
- Java for builds: `C:\Users\jacqu\.jdks\jdk-21.0.11+10`
- Built jars land in: `C:\bbs-mod-build\bbs-mod-1.20.1\libs`

## Build Command

From this folder:

```powershell
$env:JAVA_HOME='C:\Users\jacqu\.jdks\jdk-21.0.11+10'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat build
```

Do not run the mod in Minecraft unless explicitly asked. The normal deliverable is the jar in `C:\bbs-mod-build\bbs-mod-1.20.1\libs`.

## Things This Port Must Preserve

- The ModernUI build setup and local `libs/ModernUI-Fabric-1.20.1-3.12.0.1-universal.jar` dependency.
- The custom video settings wrapper in `ValueVideoSettings`, including the grouped video UI.
- The custom 1024x1024 `icons.png` atlas. When upstream adds icons, paste only the new icon cells into the atlas instead of replacing it.
- The custom replay list/grid, multi-replay mirroring, pose tab expansion, and live recording helpers.
- The custom timeline/ruler styling, clip layers, clip previews, waveform/ruler behavior, and dope sheet tweaks.
- The custom UI/theme/background/dashboard work already in this port.

## High-Conflict Areas

These files are where upstream updates usually collide with this port:

- `src/main/java/mchorse/bbs_mod/BBSSettings.java`
- `src/main/java/mchorse/bbs_mod/settings/values/ui/ValueVideoSettings.java`
- `src/client/java/mchorse/bbs_mod/settings/ui/UIVideoSettingsOverlayPanel.java`
- `src/client/java/mchorse/bbs_mod/settings/ui/UIValueMap.java`
- `src/client/java/mchorse/bbs_mod/ui/UIKeys.java`
- `src/client/java/mchorse/bbs_mod/ui/Keys.java`
- `src/client/java/mchorse/bbs_mod/ui/dashboard/UIDashboard.java`
- `src/client/java/mchorse/bbs_mod/ui/film/controller/UIFilmController.java`
- `src/client/java/mchorse/bbs_mod/ui/film/controller/OrbitFilmCameraController.java`
- `src/client/java/mchorse/bbs_mod/ui/film/replays/UIReplaysEditor.java`
- `src/client/java/mchorse/bbs_mod/ui/film/replays/UIReplaysEditorUtils.java`
- `src/client/java/mchorse/bbs_mod/ui/film/UIClips.java`
- `src/client/java/mchorse/bbs_mod/ui/framework/elements/input/UITransform.java`
- `src/client/java/mchorse/bbs_mod/ui/framework/elements/input/UIPropTransform.java`
- `src/client/java/mchorse/bbs_mod/ui/framework/elements/input/keyframes/factories/*`
- `src/client/java/mchorse/bbs_mod/ui/framework/elements/input/keyframes/graphs/UIKeyframeDopeSheet.java`
- `src/client/resources/assets/bbs/assets/textures/icons.png`
- `src/client/resources/assets/bbs/assets/strings/en_us.json`

## Update Workflow

1. Clone the newest upstream `Wemppy4/bbs-fs` into a temp folder.
2. Compare it against `G:\Other computers\My Computer\codex\bbs-fs-1.20.1`.
3. Merge those changes into a temporary copy of this port first.
4. Preserve this port's custom UI and build setup while accepting upstream feature behavior.
5. Build the temp copy.
6. Only after it builds, mirror the resolved `src` folder back into this port.
7. Build this real port and give the jar path.

## Base Prompt For Next Time

```text
Here is my BBS mod port:
G:\Other computers\My Computer\codex\bbs-mod-1.20.1-ported

Use Java 21 from:
C:\Users\jacqu\.jdks\jdk-21.0.11+10

Pull the newest 1.20.1 Fabric changes from:
https://github.com/Wemppy4/bbs-fs

Use this old upstream base for comparison:
G:\Other computers\My Computer\codex\bbs-fs-1.20.1

Implement the new upstream features into my port, preserve my custom UI/build changes listed in UPSTREAM_SYNC.md, build the jar, and do not run Minecraft. Tell me the changes as features, not as code.
```

