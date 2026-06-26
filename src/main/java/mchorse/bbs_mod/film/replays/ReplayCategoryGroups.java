package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Container of per-category {@link ReplayCategoryGroup} entries on {@link
 * mchorse.bbs_mod.film.Film}. Keyed by the category name (matching
 * {@link Replay#category}). Groups are auto-created on first access so the
 * UI / cascade code can call {@link #getOrCreate(String)} freely without
 * worrying about lifecycle.
 *
 * <p>Persisted as a map (category name → group data) so existing films load
 * without migration.
 */
public class ReplayCategoryGroups extends ValueGroup
{
    /** Insertion-ordered so file output is stable across saves. */
    private final Map<String, ReplayCategoryGroup> groups = new LinkedHashMap<>();

    public ReplayCategoryGroups(String id)
    {
        super(id);
    }

    /**
     * @return The group for {@code category}, creating it if missing. Never
     *         {@code null} unless {@code category} is null/empty.
     */
    public ReplayCategoryGroup getOrCreate(String category)
    {
        if (category == null || category.isEmpty())
        {
            return null;
        }

        ReplayCategoryGroup group = this.groups.get(category);

        if (group == null)
        {
            group = new ReplayCategoryGroup(category);
            this.groups.put(category, group);
            this.add(group);
        }

        return group;
    }

    /**
     * @return The existing group for {@code category} without creating it,
     *         or {@code null} if no group keyframes have been touched yet.
     *         Used on the render hot path so we don't allocate empty groups.
     */
    public ReplayCategoryGroup peek(String category)
    {
        if (category == null || category.isEmpty())
        {
            return null;
        }

        ReplayCategoryGroup group = this.groups.get(category);

        /* Don't expose empty groups — saves us a few branches downstream. */
        return group != null && group.hasAnyKeyframes() ? group : null;
    }

    public Collection<ReplayCategoryGroup> getAllGroups()
    {
        return this.groups.values();
    }

    public List<ReplayCategoryGroup> peekCascade(String category)
    {
        List<ReplayCategoryGroup> cascade = new ArrayList<>();
        String normalized = Replay.normalizeCategory(category);

        if (normalized.isEmpty())
        {
            return cascade;
        }

        StringBuilder path = new StringBuilder();

        for (String segment : normalized.split("/"))
        {
            if (path.length() > 0)
            {
                path.append('/');
            }

            path.append(segment);

            ReplayCategoryGroup group = this.peek(path.toString());

            if (group != null)
            {
                cascade.add(group);
            }
        }

        return cascade;
    }

    /**
     * Like {@link #peekCascade} but returns groups along the category path
     * that have at least one ACTION clip (instead of keyframes). Used by
     * {@code Replay.applyClientActions} so a group's action clips (e.g. a
     * "look" clip) are applied to every member replay individually, without
     * copying any clip into the member's own action track.
     */
    public List<ReplayCategoryGroup> peekCascadeActions(String category)
    {
        List<ReplayCategoryGroup> cascade = new ArrayList<>();
        String normalized = Replay.normalizeCategory(category);

        if (normalized.isEmpty())
        {
            return cascade;
        }

        StringBuilder path = new StringBuilder();

        for (String segment : normalized.split("/"))
        {
            if (path.length() > 0)
            {
                path.append('/');
            }

            path.append(segment);

            ReplayCategoryGroup group = this.groups.get(path.toString());

            if (group != null && group.hasAnyActions())
            {
                cascade.add(group);
            }
        }

        return cascade;
    }

    /**
     * Rename an existing group (when the user renames the underlying
     * category). No-op if the source doesn't exist or the destination
     * already exists.
     */
    public void rename(String oldName, String newName)
    {
        if (oldName == null || newName == null || oldName.equals(newName))
        {
            return;
        }

        ReplayCategoryGroup group = this.groups.remove(oldName);

        if (group == null || this.groups.containsKey(newName))
        {
            return;
        }

        this.remove(group);

        ReplayCategoryGroup renamed = new ReplayCategoryGroup(newName);
        renamed.visible.copyKeyframes(group.visible);
        renamed.color.copyKeyframes(group.color);
        renamed.transform.copyKeyframes(group.transform);
        renamed.actions.fromData(group.actions.toData());

        this.groups.put(newName, renamed);
        this.add(renamed);
    }

    public void delete(String category)
    {
        ReplayCategoryGroup group = this.groups.remove(category);

        if (group != null)
        {
            this.remove(group);
        }
    }

    public void renamePrefix(String oldPrefix, String newPrefix)
    {
        oldPrefix = Replay.normalizeCategory(oldPrefix);
        newPrefix = Replay.normalizeCategory(newPrefix);

        if (oldPrefix.isEmpty() || oldPrefix.equals(newPrefix))
        {
            return;
        }

        Map<String, ReplayCategoryGroup> moving = new LinkedHashMap<>();

        for (Map.Entry<String, ReplayCategoryGroup> entry : new ArrayList<>(this.groups.entrySet()))
        {
            String key = entry.getKey();

            if (key.equals(oldPrefix) || key.startsWith(oldPrefix + "/"))
            {
                moving.put(key, entry.getValue());
                this.groups.remove(key);
                this.remove(entry.getValue());
            }
        }

        for (Map.Entry<String, ReplayCategoryGroup> entry : moving.entrySet())
        {
            String key = entry.getKey();
            String suffix = key.equals(oldPrefix) ? "" : key.substring(oldPrefix.length());
            ReplayCategoryGroup source = entry.getValue();
            ReplayCategoryGroup renamed = new ReplayCategoryGroup(newPrefix + suffix);

            renamed.visible.copyKeyframes(source.visible);
            renamed.color.copyKeyframes(source.color);
            renamed.transform.copyKeyframes(source.transform);
            renamed.actions.fromData(source.actions.toData());

            this.groups.put(renamed.getId(), renamed);
            this.add(renamed);
        }
    }

    public void deletePrefix(String category)
    {
        String prefix = Replay.normalizeCategory(category);

        if (prefix.isEmpty())
        {
            return;
        }

        for (Map.Entry<String, ReplayCategoryGroup> entry : new ArrayList<>(this.groups.entrySet()))
        {
            String key = entry.getKey();

            if (key.equals(prefix) || key.startsWith(prefix + "/"))
            {
                this.groups.remove(key);
                this.remove(entry.getValue());
            }
        }
    }

    @Override
    public BaseType toData()
    {
        MapType data = new MapType();

        for (Map.Entry<String, ReplayCategoryGroup> entry : this.groups.entrySet())
        {
            /* Skip empty groups — keeps saved files clean and avoids
             * resurrecting groups for deleted categories. */
            if (entry.getValue().hasAnyKeyframes() || entry.getValue().hasAnyActions())
            {
                data.put(entry.getKey(), entry.getValue().toData());
            }
        }

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.groups.clear();
        this.removeAll();

        if (!data.isMap())
        {
            return;
        }

        for (Map.Entry<String, BaseType> entry : data.asMap())
        {
            ReplayCategoryGroup group = new ReplayCategoryGroup(entry.getKey());
            BaseValue.edit(group, (g) -> g.fromData(entry.getValue()));

            this.groups.put(entry.getKey(), group);
            this.add(group);
        }
    }
}
