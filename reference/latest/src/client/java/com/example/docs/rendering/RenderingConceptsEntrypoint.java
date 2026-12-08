package com.example.docs.rendering;

import org.joml.Matrix3x2fStack;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

import com.example.docs.ExampleMod;

public class RenderingConceptsEntrypoint implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// #region registration
		HudElementRegistry.addLast(ExampleMod.id("last_element"), this::extractHud);
		// #endregion registration
	}

	// #region hud_layer
	private void extractHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		// deltaTracker is the tick progress. These examples follow the wall clock instead.
		this.drawGradientSquare(graphics);
		this.drawScalingSquare(graphics);
		this.drawRotatingSquare(graphics);
	}
	// #endregion hud_layer

	// #region gradient_square
	private void drawGradientSquare(GuiGraphicsExtractor graphics) {
		Matrix3x2fStack matrices = graphics.pose();

		matrices.pushMatrix();
		// The square is centered on the origin. This moves that center to (40, 40).
		matrices.translate(40f, 40f);
		// x1, y1, x2, y2, color along y1, color along y2. A 20×20 square centered on the origin.
		graphics.fillGradient(-10, -10, 10, 10, 0xFF414141, 0xFF000000);
		matrices.popMatrix();
	}
	// #endregion gradient_square

	// #region scaling_square
	private void drawScalingSquare(GuiGraphicsExtractor graphics) {
		Matrix3x2fStack matrices = graphics.pose();

		matrices.pushMatrix();
		// Oscillates between 1 and 2.
		float scaleAmount = Mth.sin(Util.getMillis() / 500F) / 2F + 1.5F;

		// scale() is called last, so it runs first and the square grows around its own center.
		matrices.translate(110f, 40f);
		matrices.scale(scaleAmount, scaleAmount);
		graphics.fillGradient(-10, -10, 10, 10, 0xFF414141, 0xFF000000);
		matrices.popMatrix();
	}
	// #endregion scaling_square

	// #region rotating_square
	private void drawRotatingSquare(GuiGraphicsExtractor graphics) {
		Matrix3x2fStack matrices = graphics.pose();

		matrices.pushMatrix();
		// One full turn every 7.2 seconds. rotate() takes radians, and positive angles turn clockwise.
		float rotationRadians = (float) Math.toRadians((Util.getMillis() / 20.0) % 360.0);

		// rotate() is called last, so the centered square spins around its own center, then moves to (180, 40).
		matrices.translate(180f, 40f);
		matrices.rotate(rotationRadians);
		graphics.fillGradient(-10, -10, 10, 10, 0xFF414141, 0xFF000000);
		matrices.popMatrix();
	}
	// #endregion rotating_square
}
