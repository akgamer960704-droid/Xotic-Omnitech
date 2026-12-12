package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads and caches unaltered Wavefront .obj entity meshes exported from Blockbench
 * and renders them directly into Minecraft's QUAD VertexConsumer pipeline.
 */
public final class ObjEntityMesh {
    private static final Map<ResourceLocation, ObjEntityMesh> CACHE = new ConcurrentHashMap<>();

    private final float[] verts;   // x,y,z per vertex (4 vertices per quad)
    private final float[] uvs;     // u,v per vertex
    private final float[] normals; // nx,ny,nz per vertex
    private final int quadCount;

    private ObjEntityMesh(float[] verts, float[] uvs, float[] normals, int quadCount) {
        this.verts = verts;
        this.uvs = uvs;
        this.normals = normals;
        this.quadCount = quadCount;
    }

    public static ObjEntityMesh get(String entityObjName) {
        ResourceLocation loc = new ResourceLocation(XoticOmnitechMod.MOD_ID, "models/entity/" + entityObjName + ".obj");
        return CACHE.computeIfAbsent(loc, ObjEntityMesh::load);
    }

    public static void clearCache() {
        CACHE.clear();
    }

    private static ObjEntityMesh load(ResourceLocation loc) {
        Optional<Resource> resOpt = Minecraft.getInstance().getResourceManager().getResource(loc);
        if (resOpt.isEmpty()) {
            XoticOmnitechMod.LOGGER.warn("Missing entity OBJ mesh: {}", loc);
            return new ObjEntityMesh(new float[0], new float[0], new float[0], 0);
        }

        List<float[]> posList = new ArrayList<>();
        List<float[]> uvList = new ArrayList<>();
        List<float[]> normList = new ArrayList<>();
        List<int[][]> quads = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new InputStreamReader(resOpt.get().open(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.startsWith("v ")) {
                    String[] p = line.split("\\s+");
                    if (p.length >= 4) {
                        posList.add(new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                    }
                } else if (line.startsWith("vt ")) {
                    String[] p = line.split("\\s+");
                    if (p.length >= 3) {
                        // Flip V to match Minecraft top-left texture UV convention (same as forge:obj flip_v: true)
                        uvList.add(new float[]{Float.parseFloat(p[1]), 1.0F - Float.parseFloat(p[2])});
                    }
                } else if (line.startsWith("vn ")) {
                    String[] p = line.split("\\s+");
                    if (p.length >= 4) {
                        normList.add(new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                    }
                } else if (line.startsWith("f ")) {
                    String[] p = line.split("\\s+");
                    int n = p.length - 1;
                    if (n < 3) continue;
                    int[][] indices = new int[n][3];
                    for (int i = 0; i < n; i++) {
                        String[] parts = p[i + 1].split("/");
                        indices[i][0] = parseIdx(parts, 0, posList.size());
                        indices[i][1] = parseIdx(parts, 1, uvList.size());
                        indices[i][2] = parseIdx(parts, 2, normList.size());
                    }
                    if (n == 3) {
                        // Emit triangle as degenerate quad (v0, v1, v2, v2)
                        quads.add(new int[][]{indices[0], indices[1], indices[2], indices[2]});
                    } else if (n == 4) {
                        quads.add(new int[][]{indices[0], indices[1], indices[2], indices[3]});
                    } else {
                        for (int i = 1; i + 1 < n; i++) {
                            quads.add(new int[][]{indices[0], indices[i], indices[i + 1], indices[i + 1]});
                        }
                    }
                }
            }
        } catch (Exception e) {
            XoticOmnitechMod.LOGGER.error("Failed parsing OBJ mesh {}", loc, e);
            return new ObjEntityMesh(new float[0], new float[0], new float[0], 0);
        }

        int qCount = quads.size();
        float[] vArr = new float[qCount * 12];
        float[] uvArr = new float[qCount * 8];
        float[] nArr = new float[qCount * 12];

        for (int q = 0; q < qCount; q++) {
            int[][] face = quads.get(q);
            for (int k = 0; k < 4; k++) {
                int vi = face[k][0];
                int ti = face[k][1];
                int ni = face[k][2];
                float[] pos = (vi >= 0 && vi < posList.size()) ? posList.get(vi) : new float[]{0, 0, 0};
                float[] uv = (ti >= 0 && ti < uvList.size()) ? uvList.get(ti) : new float[]{0, 0};
                float[] nrm = (ni >= 0 && ni < normList.size()) ? normList.get(ni) : new float[]{0, 1, 0};

                int vBase = (q * 4 + k) * 3;
                int tBase = (q * 4 + k) * 2;
                vArr[vBase] = pos[0];
                vArr[vBase + 1] = pos[1];
                vArr[vBase + 2] = pos[2];
                uvArr[tBase] = uv[0];
                uvArr[tBase + 1] = uv[1];
                nArr[vBase] = nrm[0];
                nArr[vBase + 1] = nrm[1];
                nArr[vBase + 2] = nrm[2];
            }
        }
        return new ObjEntityMesh(vArr, uvArr, nArr, qCount);
    }

    private static int parseIdx(String[] parts, int idx, int size) {
        if (idx >= parts.length || parts[idx].isEmpty()) return -1;
        int v = Integer.parseInt(parts[idx]);
        return v > 0 ? v - 1 : size + v;
    }

    public void render(PoseStack poseStack, VertexConsumer vc, int packedLight) {
        render(poseStack, vc, packedLight, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    public void render(PoseStack poseStack, VertexConsumer vc, int packedLight, float r, float g, float b, float a) {
        if (quadCount == 0) return;
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();

        for (int q = 0; q < quadCount; q++) {
            for (int k = 0; k < 4; k++) {
                int vBase = (q * 4 + k) * 3;
                int tBase = (q * 4 + k) * 2;
                vc.vertex(mat, verts[vBase], verts[vBase + 1], verts[vBase + 2])
                        .color(r, g, b, a)
                        .uv(uvs[tBase], uvs[tBase + 1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(packedLight)
                        .normal(normMat, normals[vBase], normals[vBase + 1], normals[vBase + 2])
                        .endVertex();
            }
        }
    }
}
