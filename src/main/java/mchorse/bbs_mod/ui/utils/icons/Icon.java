package mchorse.bbs_mod.ui.utils.icons;

import mchorse.bbs_mod.resources.Link;

public class Icon
{
    public final Link texture;
    public final String id;
    public final int x;
    public final int y;
    public final int w;
    public final int h;
    public int textureW = 256;
    public int textureH = 256;
    public float sourceScale = 1F;

    public Icon(Link texture, String id, int x, int y)
    {
        this(texture, id, x, y, 16, 16);
    }

    public Icon(Link texture, String id, int x, int y, int w, int h)
    {
        this.texture = texture;
        this.id = id;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;

        if (texture != null && Link.ASSETS.equals(texture.source) && "textures/icons.png".equals(texture.path))
        {
            this.textureW = 1024;
            this.textureH = 1024;
            this.sourceScale = 4F;
        }
    }

    public Icon(Link texture, String id, int x, int y, int w, int h, int textureW, int textureH)
    {
        this(texture, id, x, y, w, h);

        this.textureW = textureW;
        this.textureH = textureH;
    }

    public float sourceX()
    {
        return this.x * this.sourceScale;
    }

    public float sourceY()
    {
        return this.y * this.sourceScale;
    }

    public float sourceW()
    {
        return this.w * this.sourceScale;
    }

    public float sourceH()
    {
        return this.h * this.sourceScale;
    }
}
