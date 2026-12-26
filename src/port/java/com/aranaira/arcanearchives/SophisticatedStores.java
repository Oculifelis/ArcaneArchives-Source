package com.aranaira.arcanearchives;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Physical slot ranges for a Sophisticated Storage controller's exposed item handler. */
final class SophisticatedStores {
    record Range(BlockPos pos, int start, int end) {}
    private record Methods(Method positions, Method slots, Method controller) {}
    private static final ClassValue<Methods> API = new ClassValue<>() {
        protected Methods computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                try {
                    if (c.getName().equals("net.p3pp3rf1y.sophisticatedcore.controller.ControllerBlockEntityBase"))
                        return new Methods(c.getMethod("getStoragePositions"), c.getMethod("getSlots", int.class), null);
                    if (c.getName().equals("net.p3pp3rf1y.sophisticatedstorage.block.StorageIOBlockEntity"))
                        return new Methods(null, null, c.getMethod("getControllerPos"));
                } catch (NoSuchMethodException ignored) { break; }
            }
            return new Methods(null, null, null);
        }
    };

    static List<Range> ranges(ServerLevel level, BlockPos pos, int size) {
        var direct = List.of(new Range(pos, 0, size));
        if (!com.aranaira.arcanearchives.ArchiveModules.SOPHISTICATEDSTORAGE) return direct;
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) return direct;
        try {
            var api = API.get(entity.getClass());
            if (api.controller != null) {
                var link = (Optional<?>) api.controller.invoke(entity);
                if (!(link.orElse(null) instanceof BlockPos target) || !level.hasChunkAt(target)) return direct;
                entity = level.getBlockEntity(target);
                if (entity == null) return direct;
                api = API.get(entity.getClass());
            }
            if (api.positions == null) return direct;
            var members = (List<?>) api.positions.invoke(entity);
            var ranges = new ArrayList<Range>(members.size());
            int start = 0;
            for (int i = 0; i < members.size(); i++) {
                int slots = (int) api.slots.invoke(entity, i);
                if (!(members.get(i) instanceof BlockPos member) || slots < 0 || slots > size - start) return direct;
                ranges.add(new Range(member, start, start + slots));
                start += slots;
            }
            return start == size ? ranges : direct;
        } catch (ReflectiveOperationException e) {
            return direct;
        }
    }
}
