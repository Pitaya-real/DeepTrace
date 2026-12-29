package com.deeptrace.client.render;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Render {
    /** Vị trí và hướng camera của khung hình hiện tại, do CameraMixin cập nhật. */
    public static Vec3 cameraPos = Vec3.ZERO;
    public static final Quaternionf cameraRotation = new Quaternionf();

    /** Gọi trong onRenderWorld. Luôn vẽ xuyên tường. */
    public static void box(AABB box, int argb, float width) {
        Gizmos.cuboid(box, GizmoStyle.stroke(argb, width)).setAlwaysOnTop();
    }

    public static void filledBox(AABB box, int argb, float width) {
        int fill = (argb & 0x00FFFFFF) | 0x30000000;
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(argb, width, fill)).setAlwaysOnTop();
    }

    public static void line(Vec3 from, Vec3 to, int argb, float width) {
        Gizmos.line(from, to, argb, width).setAlwaysOnTop();
    }

    /** Đổi toạ độ thế giới sang toạ độ GUI. Trả về null nếu nằm sau camera. */
    public static float[] project(GuiGraphics g, Vec3 pos) {
        Vector3f v = new Vector3f(
                (float) (pos.x - cameraPos.x), (float) (pos.y - cameraPos.y), (float) (pos.z - cameraPos.z));
        new Quaternionf(cameraRotation).conjugate().transform(v);
        if (v.z > -0.05f) return null;
        double fov = Math.toRadians(Minecraft.getInstance().options.fov().get());
        float focal = (float) (g.guiHeight() / 2.0 / Math.tan(fov / 2));
        return new float[] {
            g.guiWidth() / 2f + v.x / -v.z * focal,
            g.guiHeight() / 2f - v.y / -v.z * focal
        };
    }

    /** Bảng nhãn nổi gắn với một điểm trong thế giới. */
    public static void label(GuiGraphics g, Vec3 pos, List<String> lines, float scale, float opacity, int accent) {
        float[] p = project(g, pos);
        if (p == null || p[0] < -100 || p[1] < -100 || p[0] > g.guiWidth() + 100 || p[1] > g.guiHeight() + 100) return;
        Font font = Minecraft.getInstance().font;
        int width = 0;
        for (String line : lines) width = Math.max(width, font.width(line));
        width += 8;
        int height = lines.size() * 10 + 4;
        int alpha = Math.max(16, (int) (opacity * 255));

        g.pose().pushMatrix();
        g.pose().translate(p[0], p[1]);
        g.pose().scale(scale, scale);
        int x = -width / 2;
        int y = -height;
        g.fill(x, y, x + width, y + height, ((alpha * 7 / 8) << 24) | 0x10141C);
        g.fill(x, y, x + width, y + 1, (alpha << 24) | (accent & 0xFFFFFF));
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x + 4, y + 3 + i * 10, (alpha << 24) | 0xFFFFFF, true);
        }
        g.pose().popMatrix();
    }
}
