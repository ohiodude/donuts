package com.donut.render;

import com.donut.module.FinderModule;
import com.donut.module.Module;
import com.donut.module.ModuleManager;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Translucent box rendering built on the 1.21.11 custom render pipeline approach from the Fabric docs.
 * Outlines are drawn as thin cuboids so thickness is fully adjustable.
 */
public final class WorldDraw {
	private static final RenderPipeline PIPE_THROUGH = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
		.withLocation(Identifier.fromNamespaceAndPath("donut", "pipeline/filled_through_walls"))
		.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
		.build());
	private static final RenderPipeline PIPE_NORMAL = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
		.withLocation(Identifier.fromNamespaceAndPath("donut", "pipeline/filled_depth"))
		.build());

	private static final Batch THROUGH = new Batch(PIPE_THROUGH);
	private static final Batch NORMAL = new Batch(PIPE_NORMAL);

	private WorldDraw() {}

	// ------------------------------------------------------------------ event

	public static void onRender(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;

		boolean any = false;
		for (Module m : ModuleManager.all()) if (m.enabled && m instanceof FinderModule) any = true;
		if (!any) return;

		PoseStack matrices = context.matrices();
		Vec3 camera = context.worldState().cameraRenderState.pos;

		try {
			matrices.pushPose();
			try {
				matrices.translate(-camera.x, -camera.y, -camera.z);
				Matrix4fc pose = matrices.last().pose();
				for (Module m : ModuleManager.all()) {
					if (m.enabled && m instanceof FinderModule f) f.render(camera, pose);
				}
			} finally {
				matrices.popPose();
			}
			THROUGH.flush(mc);
			NORMAL.flush(mc);
		} catch (Throwable t) {
			// Never crash the game from a render hook: report, switch the finders off.
			System.err.println("[Donut] World rendering failed; finder modules disabled: " + t);
			t.printStackTrace();
			for (Module m : ModuleManager.all()) if (m instanceof FinderModule) m.enabled = false;
			THROUGH.reset();
			NORMAL.reset();
		}
	}

	public static void close() {
		THROUGH.close();
		NORMAL.close();
	}

	// ------------------------------------------------------------------ shapes

	public static void fill(boolean through, Matrix4fc m, AABB b, int rgb, float alpha) {
		if (alpha <= 0.001f) return;
		box(through, m, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, rgb, alpha);
	}

	/** 12 thin cuboids, arranged so none overlap (no double-alpha at corners). */
	public static void outline(boolean through, Matrix4fc m, AABB b, float t, int rgb, float alpha) {
		if (alpha <= 0.001f) return;
		double h = t / 2.0;
		double x0 = b.minX, x1 = b.maxX, y0 = b.minY, y1 = b.maxY, z0 = b.minZ, z1 = b.maxZ;
		double[] ys = {y0, y1}, zs = {z0, z1}, xs = {x0, x1};
		for (double y : ys) {
			for (double z : zs) {
				box(through, m, x0 - h, y - h, z - h, x1 + h, y + h, z + h, rgb, alpha); // along X
			}
		}
		for (double x : xs) {
			for (double z : zs) {
				box(through, m, x - h, y0 + h, z - h, x + h, y1 - h, z + h, rgb, alpha); // along Y
			}
		}
		for (double x : xs) {
			for (double y : ys) {
				box(through, m, x - h, y - h, z0 + h, x + h, y + h, z1 - h, rgb, alpha); // along Z
			}
		}
	}

	/** Short bars at each of the 8 corners. */
	public static void corners(boolean through, Matrix4fc m, AABB b, float t, float lengthFrac, int rgb, float alpha) {
		if (alpha <= 0.001f) return;
		double h = t / 2.0;
		double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
		double lx = (b.maxX - b.minX) * lengthFrac, ly = (b.maxY - b.minY) * lengthFrac, lz = (b.maxZ - b.minZ) * lengthFrac;
		for (int i = 0; i < 2; i++) {
			for (int j = 0; j < 2; j++) {
				for (int k = 0; k < 2; k++) {
					double cx = xs[i], cy = ys[j], cz = zs[k];
					double dx = i == 0 ? 1 : -1, dy = j == 0 ? 1 : -1, dz = k == 0 ? 1 : -1;
					boxAny(through, m, cx - h * dx, cy - h, cz - h, cx + lx * dx, cy + h, cz + h, rgb, alpha);
					boxAny(through, m, cx - h, cy + h * dy, cz - h, cx + h, cy + ly * dy, cz + h, rgb, alpha);
					boxAny(through, m, cx - h, cy - h, cz + h * dz, cx + h, cy + h, cz + lz * dz, rgb, alpha);
				}
			}
		}
	}

	private static void boxAny(boolean through, Matrix4fc m, double ax, double ay, double az, double bx, double by, double bz, int rgb, float alpha) {
		box(through, m, Math.min(ax, bx), Math.min(ay, by), Math.min(az, bz), Math.max(ax, bx), Math.max(ay, by), Math.max(az, bz), rgb, alpha);
	}

	private static void box(boolean through, Matrix4fc m, double x0, double y0, double z0, double x1, double y1, double z1, int rgb, float alpha) {
		Batch batch = through ? THROUGH : NORMAL;
		BufferBuilder buf = batch.buffer();
		float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, bl = (rgb & 255) / 255f;
		float a = Math.max(0f, Math.min(1f, alpha));
		filledBox(m, buf, (float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, r, g, bl, a);
		batch.used = true;
	}

	private static void filledBox(Matrix4fc p, BufferBuilder buffer, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float red, float green, float blue, float alpha) {
		// Front
		buffer.addVertex(p, minX, minY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, minY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, maxY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, maxY, maxZ).setColor(red, green, blue, alpha);
		// Back
		buffer.addVertex(p, maxX, minY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, minY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, maxY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, maxY, minZ).setColor(red, green, blue, alpha);
		// Left
		buffer.addVertex(p, minX, minY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, minY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, maxY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, maxY, minZ).setColor(red, green, blue, alpha);
		// Right
		buffer.addVertex(p, maxX, minY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, minY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, maxY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, maxY, maxZ).setColor(red, green, blue, alpha);
		// Top
		buffer.addVertex(p, minX, maxY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, maxY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, maxY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, maxY, minZ).setColor(red, green, blue, alpha);
		// Bottom
		buffer.addVertex(p, minX, minY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, minY, minZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, maxX, minY, maxZ).setColor(red, green, blue, alpha);
		buffer.addVertex(p, minX, minY, maxZ).setColor(red, green, blue, alpha);
	}

	// ------------------------------------------------------------------ batch (extract + draw)

	private static final class Batch {
		private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
		private static final Vector3f MODEL_OFFSET = new Vector3f();
		private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

		private final RenderPipeline pipeline;
		private final ByteBufferBuilder allocator = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
		private BufferBuilder buffer;
		private MappableRingBuffer vertexBuffer;
		boolean used;

		Batch(RenderPipeline pipeline) {
			this.pipeline = pipeline;
		}

		BufferBuilder buffer() {
			if (buffer == null) {
				buffer = new BufferBuilder(allocator, pipeline.getVertexFormatMode(), pipeline.getVertexFormat());
			}
			return buffer;
		}

		void flush(Minecraft client) {
			if (buffer == null) return;
			if (!used) {
				buffer = null;
				return;
			}
			used = false;

			MeshData built = buffer.buildOrThrow();
			MeshData.DrawState params = built.drawState();
			VertexFormat format = params.format();

			GpuBuffer vertices = upload(params, format, built);
			draw(client, built, params, vertices, format);

			vertexBuffer.rotate();
			buffer = null;
		}

		private GpuBuffer upload(MeshData.DrawState params, VertexFormat format, MeshData built) {
			int size = params.vertexCount() * format.getVertexSize();

			if (vertexBuffer == null || vertexBuffer.size() < size) {
				if (vertexBuffer != null) vertexBuffer.close();
				vertexBuffer = new MappableRingBuffer(() -> "donut finder vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, size);
			}

			CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
			try (GpuBuffer.MappedView view = encoder.mapBuffer(vertexBuffer.currentBuffer().slice(0, built.vertexBuffer().remaining()), false, true)) {
				MemoryUtil.memCopy(built.vertexBuffer(), view.data());
			}
			return vertexBuffer.currentBuffer();
		}

		private void draw(Minecraft client, MeshData built, MeshData.DrawState params, GpuBuffer vertices, VertexFormat format) {
			GpuBuffer indices;
			VertexFormat.IndexType indexType;

			if (pipeline.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
				built.sortQuads(allocator, RenderSystem.getProjectionType().vertexSorting());
				indices = pipeline.getVertexFormat().uploadImmediateIndexBuffer(built.indexBuffer());
				indexType = built.drawState().indexType();
			} else {
				RenderSystem.AutoStorageIndexBuffer shape = RenderSystem.getSequentialBuffer(pipeline.getVertexFormatMode());
				indices = shape.getBuffer(params.indexCount());
				indexType = shape.type();
			}

			GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
				.writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "donut finder rendering",
				client.getMainRenderTarget().getColorTextureView(), OptionalInt.empty(),
				client.getMainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
				pass.setPipeline(pipeline);
				RenderSystem.bindDefaultUniforms(pass);
				pass.setUniform("DynamicTransforms", transforms);
				pass.setVertexBuffer(0, vertices);
				pass.setIndexBuffer(indices, indexType);
				pass.drawIndexed(0, 0, params.indexCount(), 1);
			}

			built.close();
		}

		/** Drops any half-built data after an error. */
		void reset() {
			buffer = null;
			used = false;
		}

		void close() {
			allocator.close();
			if (vertexBuffer != null) {
				vertexBuffer.close();
				vertexBuffer = null;
			}
		}
	}
}
