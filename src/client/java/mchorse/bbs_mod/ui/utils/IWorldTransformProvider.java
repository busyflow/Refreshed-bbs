package mchorse.bbs_mod.ui.utils;

import org.joml.Matrix4f;

/**
 * Supplies the absolute world matrix of the element a transform editor edits.
 */
public interface IWorldTransformProvider
{
    boolean getWorldMatrix(Matrix4f out);
}
