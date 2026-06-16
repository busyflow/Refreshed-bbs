package mchorse.bbs_mod.client.renderer;

import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.WeakHashMap;

public class GlobalModelBlockRegistry
{
    private static final java.util.Set<ModelBlockEntity> BLOCKS =
        Collections.newSetFromMap(new WeakHashMap<>());

    public static void register(ModelBlockEntity entity)
    {
        BLOCKS.add(entity);
    }

    public static void clear()
    {
        BLOCKS.clear();
    }

    public static List<ModelBlockEntity> snapshot()
    {
        return new ArrayList<>(BLOCKS);
    }
}
