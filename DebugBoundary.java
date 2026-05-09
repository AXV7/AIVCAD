import com.example.aiparamcad.layer3.modeling.primitives.PrimBuilder;
import com.example.aiparamcad.layer3.modeling.topology.GeometryFactory;
import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.fea.*;
import com.example.aiparamcad.layer4.simulation.mesh.*;

public class DebugBoundary {
    public static void main(String[] args) {
        GeometryFactory gf = new GeometryFactory();
        PrimBuilder b = new PrimBuilder(gf);
        double[][] segs = {{20,0,15},{17,15,25},{20,25,40},{16,40,50},{20,50,60},
            {30,60,80},{33,80,90},{30,90,110},{34,110,120},{30,120,130},
            {15,130,150},{12,150,160},{15,160,190}};
        Shell s = b.steppedShaft(segs);
        SteppedShaftHexMeshGenerator g = new SteppedShaftHexMeshGenerator();
        Mesh m = g.generate(s, 4.0);
        System.out.printf("Nodes: %d, Elems: %d%n", m.nodeCount(), m.elementCount());
        for (var e : m.boundaryNodeSets.entrySet())
            System.out.printf("  %s: %d nodes%n", e.getKey(), e.getValue().size());
        // Check a few nodes
        int found=0;
        for (var n : m.nodes) {
            if (n.z >= 15 && n.z <= 25) {
                double r = Math.sqrt(n.x*n.x + n.y*n.y);
                if (Math.abs(r - 17) < 0.5) found++;
            }
        }
        System.out.printf("Nodes in groove1 (z=15-25, r~17): %d%n", found);
    }
}