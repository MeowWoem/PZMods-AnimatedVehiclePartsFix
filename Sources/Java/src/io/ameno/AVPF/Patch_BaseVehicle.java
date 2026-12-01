package io.ameno.AVPF;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.zed_0xff.zombie_buddy.Patch;
import zombie.vehicles.BaseVehicle;
import zombie.vehicles.BaseVehicle.ModelInfo;
import zombie.vehicles.VehiclePart;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class Patch_BaseVehicle {

    public static final Field LIGHTS_FIELD = resolveLightsField();

    public static final int LAST_BROKEN_MAJOR = 42;
    public static final int LAST_BROKEN_MINOR = 22;

    private static volatile Boolean needsModelFix = null;

    public static Field resolveLightsField() {
        try {
            Field f = BaseVehicle.class.getDeclaredField("lights");
            f.setAccessible(true);
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    @Patch(className = "zombie.vehicles.BaseVehicle", methodName = "adoptParts")
    public static class PatchAdoptParts {
        @Patch.OnExit
        public static void exit(@Patch.This BaseVehicle vehicle) {
            if (needsModelFix()) {
                readoptModelParts(vehicle);
            }
            readoptLightsList(vehicle);
        }
    }

    public static boolean needsModelFix() {
        Boolean v = needsModelFix;
        if (v == null) {
            synchronized (Patch_BaseVehicle.class) {
                v = needsModelFix;
                if (v == null) {
                    v = computeNeedsModelFix();
                    needsModelFix = v;
                }
            }
        }
        return v;
    }

    private static boolean computeNeedsModelFix() {
        int[] ver = detectGameVersion();
        if (ver == null) {
            System.out.println("[AVPF] Game version not detected, applying full fix.");
            return true;
        }
        boolean broken = ver[0] < LAST_BROKEN_MAJOR || (ver[0] == LAST_BROKEN_MAJOR && ver[1] <= LAST_BROKEN_MINOR);
        System.out.println("[AVPF] Game version " + ver[0] + "." + ver[1] + (broken ? " -> full fix (parts + lights)" : " -> lights fix only"));
        return broken;
    }

    public static int[] detectGameVersion() {
        Object gv = null;
        try {
            Class<?> core = Class.forName("zombie.core.Core");
            try {
                Object inst = core.getMethod("getInstance").invoke(null);
                if (inst != null) {
                    gv = core.getMethod("getGameVersion").invoke(inst);
                }
            } catch (Exception ignored) { }
            if (gv == null) {
                try {
                    Field f = core.getDeclaredField("gameVersion");
                    f.setAccessible(true);
                    gv = f.get(null);
                } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }

        if (gv == null) return null;
        try {
            Method mj = gv.getClass().getMethod("getMajor");
            Method mn = gv.getClass().getMethod("getMinor");
            return new int[] {
                ((Number) mj.invoke(gv)).intValue(),
                ((Number) mn.invoke(gv)).intValue()
            };
        } catch (Exception ignored) { }

        Matcher m = Pattern.compile("(\\d+)\\.(\\d+)").matcher(String.valueOf(gv));
        if (m.find()) {
            try {
                return new int[] { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)) };
            } catch (NumberFormatException ignored) { }
        }
        return null;
    }

    public static void readoptModelParts(BaseVehicle vehicle) {
        if (vehicle == null || vehicle.models == null) return;
        try {
            for (Object o : vehicle.models) {
                ModelInfo info = (ModelInfo) o;
                if (info == null || info.part == null) continue;
                String id = info.part.getId();
                if (id == null) continue;
                VehiclePart part = vehicle.getPartById(id);
                if (part != null && part != info.part) {
                    info.part = part;
                }
            }
        } catch (Exception e) { }
    }

    public static void readoptLightsList(BaseVehicle vehicle) {
        if (LIGHTS_FIELD == null || vehicle == null) return;
        try {
            @SuppressWarnings("unchecked")
            List<VehiclePart> lights = (List<VehiclePart>) LIGHTS_FIELD.get(vehicle);
            lights.clear();
            for (int i = 0; i < vehicle.getPartCount(); i++) {
                VehiclePart part = vehicle.getPartByIndex(i);
                if (part != null && part.getLight() != null) {
                    lights.add(part);
                }
            }
        } catch (Exception e) { }
    }

}