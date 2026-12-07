# Emulator screenshots

Captured by `AppScreenshotTest` and `OpticalGlassTest` in CI on an API 34 x86_64 emulator with
SwiftShader (software GPU). They show layout and behaviour only: colour, glass quality and
performance on the Galaxy S24 will differ.

Files prefixed `emulator-pretune-` come from CI run 47853594537 (commit e947ebb). They show
problems that commit f7b360c then tuned down: light glass over water was over-saturated (cyan),
and the sheet showed coloured blotches. Screenshots from the latest build are attached to every
CI run as the `emulator-screenshots` artifact.

* `optical_before` / `optical_after`: stripe pattern seen through an exaggerated test lens
  (M = 1.5) before and after the pattern moves 10 px. The stripes bend at the rim and the image
  inside the lens moves 15 px.
