---
title: Basic Rendering Concepts
description: Learn about the basic concepts of rendering using Minecraft's rendering engine.
authors:
  - "0x3C50"
  - IMB11
  - MildestToucan
---

<!---->

::: warning

Use of raw OpenGL is not supported on [Minecraft 26.2 as it has released with an optional Vulkan backend](https://www.minecraft.net/en-us/article/another-step-towards-vibrant-visuals-for-java-edition).
Use the `Blaze3D` layer, which sits between your code and the backend (OpenGL or Vulkan).

:::

Rendering is split into two phases.
During extraction, your code records what should be drawn.
The game builds the buffer and draws it afterward, so the next frame can be extracted while the current one is still drawing.
`GuiGraphicsExtractor` methods such as `fill` and `fillGradient` only record that state.
They do not write the HUD buffer themselves.

This page covers vertex formats, draw modes, and the matrix stack.
For a custom pipeline that does submit its own vertices, see [Rendering in the World](./world).

## The `BufferBuilder` {#the-bufferbuilder}

The `BufferBuilder` formats vertex data and uploads it to the backend.

Most HUD drawing never touches it directly.
It is still worth knowing how a buffer is laid out, because custom world rendering writes one.

### Vertex Formats {#vertex-formats}

The `VertexFormat` defines which elements a vertex contains, and the order they are written in.

The following default formats are available at `DefaultVertexFormat`:

| Element                            | Format                                            |
| ---------------------------------- | ------------------------------------------------- |
| `BLOCK`                            | `{ position, color, uv, light }`                  |
| `CHUNK_DATA_INSTANCED`             | `{ chunk position, chunk visibility }`            |
| `ENTITY`                           | `{ position, color, uv, overlay, light, normal }` |
| `ENTITY_GLINT_SPECIAL`             | `{ position, color, uv0, uv1, uv2, uv3, normal }` |
| `PARTICLE`                         | `{ position, uv, color, light }`                  |
| `POSITION`                         | `{ position }`                                    |
| `POSITION_COLOR`                   | `{ position, color }`                             |
| `POSITION_COLOR_NORMAL`            | `{ position, color, normal }`                     |
| `POSITION_COLOR_LIGHTMAP`          | `{ position, color, light }`                      |
| `POSITION_TEX`                     | `{ position, uv }`                                |
| `POSITION_TEX_COLOR`               | `{ position, uv, color }`                         |
| `POSITION_COLOR_TEX_LIGHTMAP`      | `{ position, color, uv, light }`                  |
| `POSITION_TEX_LIGHTMAP_COLOR`      | `{ position, uv, light, color }`                  |
| `POSITION_TEX_COLOR_NORMAL`        | `{ position, uv, color, normal }`                 |
| `POSITION_COLOR_LINE_WIDTH`        | `{ position, color, line width }`                 |
| `POSITION_COLOR_NORMAL_LINE_WIDTH` | `{ position, color, normal, line width }`         |

### Draw Modes {#draw-modes}

The draw mode, a `PrimitiveTopology`, decides how those vertices become lines, triangles, or quads.
A pipeline names one.
The world rendering example reads it back and branches on `PrimitiveTopology.QUADS`.

| Draw Mode          | Description                                                                                                                           |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------------- |
| `LINES`            | Each element is made up of 2 vertices and is represented as a single line.                                                            |
| `DEBUG_LINES`      | Same vertices as `LINES`, and the line is always one pixel wide.                                                                      |
| `DEBUG_LINE_STRIP` | The first line takes 2 vertices. Each additional vertex extends that line, and the line is always one pixel wide.                     |
| `POINTS`           | Each vertex is drawn as its own point.                                                                                                |
| `TRIANGLES`        | Each element is made up of 3 vertices, forming a triangle.                                                                            |
| `TRIANGLE_STRIP`   | Starts with 3 vertices for the first triangle. Each additional vertex forms a new triangle with the last two vertices.                |
| `TRIANGLE_FAN`     | Starts with 3 vertices for the first triangle. Each additional vertex forms a new triangle with the first vertex and the last vertex. |
| `QUADS`            | Each element is made up of 4 vertices, forming a quadrilateral.                                                                       |

### Writing to the `BufferBuilder` {#writing-to-the-bufferbuilder}

Once a `BufferBuilder` is ready, vertices are added one at a time with `addVertex(Matrix4fc, float, float, float)`.
The matrix is the transformation matrix, covered below.
The three floats are the vertex position.

`addVertex` returns a vertex builder for the rest of that vertex.
The values have to follow the `VertexFormat` order.
After one vertex is finished, keep adding vertices until the primitive is done.

Culling drops faces that face away from the camera.
If a face's vertices are wound in the wrong order, that face is the one that gets dropped.

#### What Is a Transformation Matrix? {#what-is-a-transformation-matrix}

A transformation matrix changes the coordinates you submit before they are drawn.
It can translate, scale, and rotate.

World rendering passes a `Matrix4fc` into `addVertex`.
HUD rendering is 2D.
`GuiGraphicsExtractor#pose()` returns a `Matrix3x2fStack`, and `fill` / `fillGradient` read that stack for you.
Set the transform, then call the draw method.
The matrix stays on the pose stack.

#### How a Triangle Strip Is Built {#how-a-triangle-strip-is-built}

A `TRIANGLE_STRIP` reuses vertices.
Suppose the strip is submitted in this order:

```text
(20, 20)
(5, 40)
(35, 40)
(20, 60)
```

The first three vertices form a triangle.
The fourth vertex forms a second triangle with the previous two.
Together they are a diamond:

![Four steps that place vertices into a triangle strip and end as a diamond](/assets/develop/rendering/concepts-practical-example-draw-process.png)

That figure is only the topology.
The example mod below does not submit these vertices.
It draws rectangles with `fillGradient`.

## The Matrix Stack {#the-matrix-stack}

HUD code transforms with the `Matrix3x2fStack` from `graphics.pose()`.

- `pushMatrix()` pushes a copy of the current matrix
- `popMatrix()` restores the matrix from before the matching `pushMatrix()`
- `translate(x, y)` moves what you draw
- `scale(x, y)` scales around the origin
- `rotate(radians)` rotates around the origin

`translate`, `scale`, and `rotate` each post-multiply.
The last call is applied to the vertex first.

::: warning

Push before you change the stack, and pop after the draw call.
If you skip the pop, every later HUD element inherits your transform.

:::

The example mod registers one HUD element:

<<< @/reference/latest/src/client/java/com/example/docs/rendering/RenderingConceptsEntrypoint.java#registration

That element draws three squares.
Each square is submitted centered on the origin, then moved into place.
`DeltaTracker` is part of the `HudElement` signature.
These animations follow the wall clock with `Util.getMillis()`, so they keep running while the game is paused.
Tick-synced animation is covered in [Rendering in the HUD](./hud#delta-tracker).

<<< @/reference/latest/src/client/java/com/example/docs/rendering/RenderingConceptsEntrypoint.java#hud_layer

### Drawing a Gradient Square {#drawing-a-gradient-square}

`fillGradient(x1, y1, x2, y2, colorFrom, colorTo)` records a rectangle.
`colorFrom` is painted along `y1`, and `colorTo` along `y2`.

The call below submits a 20×20 square from `(-10, -10)` to `(10, 10)`, so the square's center is the origin.
`translate(40, 40)` is already on the stack when `fillGradient` runs, so that center is drawn at `(40, 40)`.
`y1` is -10 and `y2` is 10, so the top edge is gray and the bottom edge is black.
The corners land on `(30, 30)` and `(50, 50)`.

<<< @/reference/latest/src/client/java/com/example/docs/rendering/RenderingConceptsEntrypoint.java#gradient_square

![A 20 by 20 gradient square, gray on top and black on the bottom, centered at (40, 40)](/assets/develop/rendering/concepts-hud-gradient-square.png)

### Scaling the Square {#scaling-the-square}

`Mth.sin` returns a value from -1 to 1.
`Mth.sin(Util.getMillis() / 500F) / 2F + 1.5F` therefore moves between 1 and 2, and it repeats about every 3 seconds.

`scale` is called after `translate`, so the scale is applied first.
The square is still centered on the origin when it is scaled, and only then moved to `(110, 40)`.
It grows and shrinks around its own center.
At 1 it is 20×20.
At 2 it is 40×40.

<<< @/reference/latest/src/client/java/com/example/docs/rendering/RenderingConceptsEntrypoint.java#scaling_square

![The same gradient square at scale 1 and at scale 2, both centered on (110, 40)](/assets/develop/rendering/concepts-hud-scaling.png)

### Rotating the Square {#rotating-the-square}

`Matrix3x2fStack.rotate` takes radians, not degrees.
`Math.toRadians` does that conversion.
On the HUD the Y axis points down, so a positive angle turns clockwise.

`rotate` is called after `translate`, so the rotation happens first.
The square is centered on the origin, which means it spins around its own center.
The translation then parks that center at `(180, 40)`.
`Util.getMillis() / 20.0` is one degree per 20 milliseconds, so a full turn takes 7.2 seconds.

<<< @/reference/latest/src/client/java/com/example/docs/rendering/RenderingConceptsEntrypoint.java#rotating_square

![The gradient square unrotated, and the same square rotated 45 degrees clockwise around (180, 40)](/assets/develop/rendering/concepts-hud-rotation.png)

At 45 degrees the corners point up, down, left, and right, and the gray top edge has rotated with them.
The diamond in the triangle-strip figure is a separate primitive, built from four submitted vertices.

World-space rendering uses a `PoseStack` instead of this 2D stack.
The [block entity renderer](../blocks/block-entity-renderer#moving-around) page rotates with `rotateDegrees` and an `Axis`.
