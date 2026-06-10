# `Modifier.dropShadow` clips bottom-right blur when shape produces `Outline.Generic` and `spread < 0`

Minimal reproducer for a rendering bug in `androidx.compose.ui.draw.dropShadow`.

## Relation to CMP-9215 / `issuetracker.google.com/issues/467297226`

This is a **sibling bug** to
[CMP-9215](https://youtrack.jetbrains.com/issue/CMP-9215) (upstream
[issuetracker 467297226](https://issuetracker.google.com/issues/467297226)),
which was resolved as Fixed.

CMP-9215 was reported with **positive** spread (`spread = 0.75.dp`) and hits the
`if (spread > 0f)` branch of `DropShadowPainter.createOuterShadowBitmap` (path
overload). The fix added a missing `configureShadow(blurFilter = ...)` to the
first `drawPath` in that branch.

This bug is in the **other branch** (`else`, i.e. `spread <= 0`) of the same
function. That branch was **not touched** by the CMP-9215 fix and is bit-for-bit
identical between affected (1.10.4) and "fixed" (1.12.0-alpha03) versions. With
negative spread + a shape that produces `Outline.Generic` (any non-uniform
`RoundedCornerShape`, any `GenericShape`), the shadow's bottom and right blur is
clipped instead of fading smoothly.

## Root cause

`androidx.compose.ui.graphics.shadow.DropShadowPainter.createOuterShadowBitmap`
(the `Path` overload):

```kotlin
private fun createOuterShadowBitmap(
    size: Size,
    path: Path,
    radius: Float,
    spread: Float,
): ImageBitmap {
    val outset = radius * 2 + spread * 2
    val shadowWidth = size.width + outset
    val shadowHeight = size.height + outset
    val shadowBitmap = ImageBitmap(...)
    val shadowCanvas = Canvas(shadowBitmap)
    with(shadowCanvas) {
        if (spread > 0f) {
            translate(radius + spread, radius + spread)   // correct
            drawPath(path, paint.configureShadow(...))    // CMP-9215 fix added configureShadow here
            drawPath(path, paint.configureShadow(Stroke, ...).apply { strokeWidth = spread * 2f })
        } else {
            paint.configureShadow(blurFilter = BlurFilter(radius))
            translate(radius, radius)                     // <-- BUG, should be (radius + spread)
            drawPath(path, paint)
        }
    }
    return shadowBitmap
}
```

The bitmap is sized for `radius + spread` of padding on each side
(`outset = 2 * (radius + spread)`). The `if` branch correctly translates the
path origin by `radius + spread`. The `else` branch translates by `radius` only.

When `spread < 0`, `radius > radius + spread`. The path is positioned too far
down-and-right inside the bitmap, leaving `|spread|` fewer pixels of bitmap
padding on the bottom and right than on the top and left. The blur of the path
(which extends `~radius` pixels in every direction) overruns the bitmap on
those sides and gets clipped.

When the resulting bitmap is then drawn back, the shadow appears shifted by
`|spread|` toward the top-left of the source rect, with the bottom-right blur
abruptly cut off.

The companion overload for `Outline.Rounded` (round-rect renderer) computes
rect bounds as `(radius, radius)..(shadowWidth - radius, shadowHeight - radius)`,
which shrinks the rect by `|spread|` when spread is negative — presumably the
intended "smaller shadow" visual. That path produces the correct result, which
is why **only shapes producing `Outline.Generic` exhibit the bug**.

### Suggested fix

```diff
         } else {
             paint.configureShadow(
                 blurFilter =
                     if (radius > 0) {
                         BlurFilter(radius)
                     } else {
                         null
                     }
             )
-            translate(radius, radius)
+            translate(radius + spread, radius + spread)
             drawPath(path, paint)
         }
```

For negative spread this gives the bottom-right blur the same `radius + spread`
padding as the top-left. (Note: for a perfect parity with the rounded-rect
renderer's "shadow shrinks when spread is negative" visual, the path would also
need to be inset by `|spread|` — but at minimum the blur clipping artifact
disappears with the translate fix alone.)

## How to run

Requires JDK 17+. From this directory:

```bash
./gradlew run
```

A window opens with two boxes, both using the same shadow spec:

```kotlin
Shadow(
    radius = 16.dp,
    spread = (-4).dp,            // <-- negative
    offset = DpOffset(0.dp, 6.dp),
    color = Color.Black,
    alpha = 0.35f,
)
```

- **Top box** — `RoundedCornerShape(16.dp)` (uniform). Produces
  `Outline.Rounded`, goes through the round-rect renderer. Shadow renders
  symmetrically and fades out smoothly on all sides.
- **Bottom box** — `RoundedCornerShape(topStart=0, topEnd=0, bottomStart=16, bottomEnd=16)`
  (non-uniform). Produces `Outline.Generic`, goes through the path renderer.
  Shadow is shifted up-and-left; the bottom and right of the blur is sharply
  cut off instead of fading.

Same artifact reproduces with any `GenericShape` that produces a rectangle
(the original CMP-9215 repro case), as long as `spread < 0`.

## Versions verified

The `translate(radius, radius)` line in the `else` branch is unchanged across
all of these:

- `androidx.compose.ui:ui-graphics` 1.10.4 (pre CMP-9215 fix, AOSP)
- `androidx.compose.ui:ui-graphics` 1.11.2 (latest stable AOSP)
- `androidx.compose.ui:ui-graphics` 1.12.0-alpha03 (latest AOSP, downloaded today)
- `org.jetbrains.compose.ui:ui-graphics` 1.11.0 (this project)
- `org.jetbrains.compose.ui:ui-graphics` 1.11.1 (latest stable CMP)
- `org.jetbrains.compose.ui:ui-graphics` 1.12.0-alpha02 (latest CMP)

This project pins `org.jetbrains.compose 1.11.0`; bumping to any later released
version reproduces the same artifact.

## Workaround for downstream code

Pass a uniform-corner `Shape` to `Modifier.dropShadow` separately from the
shape used to clip / background the content. Drives shadow rendering into the
round-rect renderer, which has no bug. Suitable when the top of the rounded
shadow can be hidden under another composable (e.g. an overlapping parent
card).
