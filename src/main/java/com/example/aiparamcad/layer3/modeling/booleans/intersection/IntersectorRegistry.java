package com.example.aiparamcad.layer3.modeling.booleans.intersection;

import com.example.aiparamcad.layer3.modeling.geometry.surface.*;
import com.example.aiparamcad.layer3.modeling.topology.Face;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * 求交器注册表。
 * 根据两个面的曲面类型，查找对应的求交器。
 */
public class IntersectorRegistry {

    private static final Logger logger = LoggerFactory.getLogger(IntersectorRegistry.class);

    private final Map<String, Intersector> registry = new HashMap<>();
    private final GenericNumericalIntersector fallback = new GenericNumericalIntersector();

    public IntersectorRegistry() {
        register(PlaneSurface.class, PlaneSurface.class, new PlanePlaneIntersector());
        register(PlaneSurface.class, CylindricalSurface.class, new BoundedPlaneCylinderIntersector());
        register(CylindricalSurface.class, PlaneSurface.class, new BoundedPlaneCylinderIntersector());
        register(CylindricalSurface.class, CylindricalSurface.class, new CylinderCylinderIntersector());
        register(PlaneSurface.class, ConicalSurface.class, new PlaneConeIntersector());
        register(ConicalSurface.class, PlaneSurface.class, new PlaneConeIntersector());
        register(PlaneSurface.class, SphereSurface.class, new PlaneSphereIntersector());
        register(SphereSurface.class, PlaneSurface.class, new PlaneSphereIntersector());
        register(SphereSurface.class, SphereSurface.class, new SphereSphereIntersector());
        register(CylindricalSurface.class, SphereSurface.class, new CylinderSphereIntersector());
        register(SphereSurface.class, CylindricalSurface.class, new CylinderSphereIntersector());
        register(ConicalSurface.class, SphereSurface.class, new ConeSphereIntersector());
        register(SphereSurface.class, ConicalSurface.class, new ConeSphereIntersector());
        register(CylindricalSurface.class, ConicalSurface.class, new CylinderConeIntersector());
        register(ConicalSurface.class, CylindricalSurface.class, new CylinderConeIntersector());
        register(ConicalSurface.class, ConicalSurface.class, new ConeConeIntersector());
        register(PlaneSurface.class, ToroidalSurface.class, new PlaneTorusIntersector());
        register(ToroidalSurface.class, PlaneSurface.class, new PlaneTorusIntersector());
        register(CylindricalSurface.class, ToroidalSurface.class, new CylinderTorusIntersector());
        register(ToroidalSurface.class, CylindricalSurface.class, new CylinderTorusIntersector());
        register(SphereSurface.class, ToroidalSurface.class, new SphereTorusIntersector());
        register(ToroidalSurface.class, SphereSurface.class, new SphereTorusIntersector());
        register(ConicalSurface.class, ToroidalSurface.class, new ConeTorusIntersector());
        register(ToroidalSurface.class, ConicalSurface.class, new ConeTorusIntersector());
        // ExtrudedSurface intersectors
        register(PlaneSurface.class, ExtrudedSurface.class, new PlaneExtrudedIntersector());
        register(ExtrudedSurface.class, PlaneSurface.class, new PlaneExtrudedIntersector());
        register(CylindricalSurface.class, ExtrudedSurface.class, new CylinderExtrudedIntersector());
        register(ExtrudedSurface.class, CylindricalSurface.class, new CylinderExtrudedIntersector());
        // Extruded-surface pairs
        register(ConicalSurface.class, ExtrudedSurface.class, new ConeExtrudedIntersector());
        register(ExtrudedSurface.class, ConicalSurface.class, new ConeExtrudedIntersector());
        register(SphereSurface.class, ExtrudedSurface.class, new SphereExtrudedIntersector());
        register(ExtrudedSurface.class, SphereSurface.class, new SphereExtrudedIntersector());
        register(ToroidalSurface.class, ExtrudedSurface.class, new TorusExtrudedIntersector());
        register(ExtrudedSurface.class, ToroidalSurface.class, new TorusExtrudedIntersector());
        register(ExtrudedSurface.class, ExtrudedSurface.class, new ExtrudedExtrudedIntersector());
        // Torus-Torus pair
        register(ToroidalSurface.class, ToroidalSurface.class, new TorusTorusIntersector());
        // NURBS pairs — delegate to generic numerical tracing
        register(NURBSSurface.class, PlaneSurface.class, fallback);
        register(NURBSSurface.class, CylindricalSurface.class, fallback);
        register(NURBSSurface.class, ConicalSurface.class, fallback);
        register(NURBSSurface.class, SphereSurface.class, fallback);
        register(NURBSSurface.class, ToroidalSurface.class, fallback);
        register(NURBSSurface.class, ExtrudedSurface.class, fallback);
        register(NURBSSurface.class, NURBSSurface.class, fallback);
    }

    /**
     * 注册一个求交器，关联两个曲面类型（顺序无关）。
     */
    public void register(Class<? extends Surface> typeA,
                         Class<? extends Surface> typeB,
                         Intersector intersector) {
        String key = buildKey(typeA, typeB);
        registry.put(key, intersector);
    }

    /**
     * 根据两个面查找求交器。若未找到专用求交器，回退到数值追踪。
     */
    public Intersector find(Face faceA, Face faceB) {
        String key = buildKey(faceA.surface.getClass(), faceB.surface.getClass());
        Intersector i = registry.get(key);
        if (i == null) {
            logger.debug("使用数值求交器: {} x {}", faceA.surface.getClass().getSimpleName(),
                    faceB.surface.getClass().getSimpleName());
            return fallback;
        }
        return i;
    }

    private String buildKey(Class<?> a, Class<?> b) {
        if (a.getName().compareTo(b.getName()) <= 0) {
            return a.getName() + "|" + b.getName();
        } else {
            return b.getName() + "|" + a.getName();
        }
    }
}