package mchorse.bbs_mod.ui.utils;

import org.joml.Matrix4f;

public class WorldTransformClipboard
{
    private static Matrix4f matrix;

    public static void set(Matrix4f matrix)
    {
        WorldTransformClipboard.matrix = matrix == null ? null : new Matrix4f(matrix);
    }

    public static boolean has()
    {
        return WorldTransformClipboard.matrix != null;
    }

    public static Matrix4f get()
    {
        return WorldTransformClipboard.matrix == null ? null : new Matrix4f(WorldTransformClipboard.matrix);
    }
}
