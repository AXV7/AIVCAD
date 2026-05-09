package com.example.aiparamcad.layer4.simulation.fea;

import com.example.aiparamcad.layer4.simulation.FEAResult;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;
import com.example.aiparamcad.layer4.simulation.mesh.Node;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Exports FEA results as a self-contained interactive Three.js HTML page.
 * Open in any browser — no server, no install.
 */
public final class ThreeJsExporter {

    private ThreeJsExporter() {}

    private static final int[][] HEX_FACES = {
            {0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4},
            {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}
    };

    /** Named data channel for multi-physics export. */
    public record PhysicsData(String name, String unit, double[] perNodeValues) {}

    public static void export(Mesh mesh, FEAResult result, String filePath) throws IOException {
        // Extract boundary faces as triangles
        List<Triangle> tris = extractBoundaryTriangles(mesh, result);

        try (PrintWriter w = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8))) {

            w.println("<!DOCTYPE html>");
            w.println("<html lang=\"zh\"><head><meta charset=\"UTF-8\">");
            w.println("<title>AI-ParamCAD FEA - Interactive 3D</title>");
            w.println("<style>");
            w.println("body{margin:0;overflow:hidden;font-family:Arial,sans-serif;}");
            w.println("#info{position:absolute;top:15px;left:15px;background:rgba(0,0,0,0.75);");
            w.println("color:#fff;padding:10px 16px;border-radius:8px;font-size:13px;line-height:1.6;}");
            w.println("#legend{position:absolute;bottom:25px;left:50%;transform:translateX(-50%);");
            w.println("background:rgba(0,0,0,0.8);color:#fff;padding:8px 16px;border-radius:8px;");
            w.println("font-size:12px;display:flex;align-items:center;gap:8px;}");
            w.println(".bar{width:200px;height:14px;border-radius:7px;}");
            w.println("button{position:absolute;top:15px;right:15px;background:#4a90d9;color:#fff;");
            w.println("border:none;padding:10px 18px;border-radius:6px;cursor:pointer;font-size:14px;}");
            w.println("button:hover{background:#357abd;}");
            w.println("</style></head><body>");

            // Info panel
            w.printf("<div id=\"info\"><b>%s</b><br>", escapeHtml("AI-ParamCAD FEA 应力分析"));
            w.printf("节点: %d | 单元: %d<br>", mesh.nodeCount(), mesh.elementCount());
            w.printf("δ<sub>max</sub>=%.4f mm | σ<sub>vm</sub>=%.1f MPa<br>",
                    result.maxDisplacement, result.maxVonMisesStress);
            w.printf("安全系数: %.2f | 求解: %d ms", result.safetyFactor, result.solveTimeMs);
            w.println("</div>");

            // Toggle button
            w.println("<button onclick=\"toggleView()\">切换: 位移 / 应力</button>");

            // Legend
            w.println("<div id=\"legend\"><span id=\"legLabel\">Von Mises 应力 (MPa)</span>");
            w.println("<span id=\"legMin\">0</span>");
            w.println("<div class=\"bar\" id=\"legBar\" style=\"background:linear-gradient(to right," +
                    "#0000ff,#00ffff,#00ff00,#ffff00,#ff0000)\"></div>");
            w.println("<span id=\"legMax\">1</span></div>");

            // Three.js CDN
            w.println("<script type=\"importmap\">{");
            w.println("\"imports\":{");
            w.println("\"three\":\"https://cdn.jsdelivr.net/npm/three@0.160.0/build/three.module.js\",");
            w.println("\"three/addons/\":\"https://cdn.jsdelivr.net/npm/three@0.160.0/examples/jsm/\"");
            w.println("}}</script>");

            // Main script
            w.println("<script type=\"module\">");
            w.println("import * as THREE from 'three';");
            w.println("import { OrbitControls } from 'three/addons/controls/OrbitControls.js';");

            // Camera & renderer
            w.println("const scene = new THREE.Scene();");
            w.println("scene.background = new THREE.Color(0x1a1a2e);");
            w.println("const cam = new THREE.PerspectiveCamera(45, innerWidth/innerHeight, 0.1, 10000);");
            w.println("cam.position.set(400, 250, 400); cam.lookAt(0, 0, 0);");
            w.println("const renderer = new THREE.WebGLRenderer({antialias:true});");
            w.println("renderer.setSize(innerWidth, innerHeight); renderer.setPixelRatio(devicePixelRatio);");
            w.println("renderer.shadowMap.enabled = true;");
            w.println("document.body.appendChild(renderer.domElement);");
            w.println("const ctrl = new OrbitControls(cam, renderer.domElement);");
            w.println("ctrl.enableDamping = true; ctrl.dampingFactor = 0.1;");

            // Lights
            w.println("scene.add(new THREE.AmbientLight(0x404060, 2.5));");
            w.println("const dl = new THREE.DirectionalLight(0xffffff, 2);");
            w.println("dl.position.set(1, 1.5, 1); scene.add(dl);");
            w.println("scene.add(new THREE.DirectionalLight(0x8899cc, 0.8));");

            // Grid
            w.println("scene.add(new THREE.GridHelper(600, 20, 0x333355, 0x222244));");

            // Wireframe outline
            w.println("const wireMat = new THREE.MeshBasicMaterial({color:0x8899aa, wireframe:true, transparent:true, opacity:0.15});");

            // Embed mesh data
            embedMeshData(w, tris);

            // Build geometry
            w.println("const geo = new THREE.BufferGeometry();");
            w.println("geo.setAttribute('position',new THREE.Float32BufferAttribute(vertices,3));");
            w.println("geo.setAttribute('color',new THREE.Float32BufferAttribute(stressColors,3));");
            w.println("geo.computeVertexNormals();");
            w.println("const mat = new THREE.MeshStandardMaterial({vertexColors:true,side:THREE.DoubleSide,");
            w.println("roughness:0.6,metalness:0.1});");
            w.println("const mesh = new THREE.Mesh(geo, mat); scene.add(mesh);");

            // Wireframe
            w.println("const wireGeo = new THREE.BufferGeometry();");
            w.println("wireGeo.setAttribute('position',new THREE.Float32BufferAttribute(vertices,3));");
            w.println("const wire = new THREE.Mesh(wireGeo, wireMat); scene.add(wire);");

            // Toggle
            w.println("let viewMode = 'stress';");
            w.println("window.toggleView = function(){");
            w.println("viewMode = viewMode==='stress'?'disp':'stress';");
            w.println("const c = viewMode==='stress'?stressColors:dispColors;");
            w.println("geo.setAttribute('color',new THREE.Float32BufferAttribute(c,3));");
            w.println("geo.attributes.color.needsUpdate = true;");
            w.println("document.getElementById('legLabel').textContent=" +
                    "viewMode==='stress'?'Von Mises 应力 (MPa)':'位移 (mm)';");
            w.println("const arr = viewMode==='stress'?stressArr:dispArr;");
            w.println("let mn=1e9,mx=-1e9;for(let v of arr){if(v<mn)mn=v;if(v>mx)mx=v;}");
            w.println("document.getElementById('legMin').textContent=mn.toFixed(1);");
            w.println("document.getElementById('legMax').textContent=mx.toFixed(1);");
            w.println("};");

            // Animate
            w.println("function anim(){requestAnimationFrame(anim);ctrl.update();");
            w.println("renderer.render(scene,cam);} anim();");

            // Resize
            w.println("addEventListener('resize',()=>{cam.aspect=innerWidth/innerHeight;");
            w.println("cam.updateProjectionMatrix();renderer.setSize(innerWidth,innerHeight);});");

            w.println("</script></body></html>");
        }
    }

    private static final int[][] TET_FACES = {
            {0, 1, 2}, {0, 1, 3}, {0, 2, 3}, {1, 2, 3}
    };

    private static List<Triangle> extractBoundaryTriangles(Mesh mesh, FEAResult result) {
        Map<String, List<int[]>> faceOwners = new LinkedHashMap<>();

        for (Mesh.ElementRef elem : mesh.allElements()) {
            int nn = elem.nodeCount();
            if (nn == 8) {
                for (int[] f : HEX_FACES) {
                    int[] nids = {elem.nodeIds()[f[0]], elem.nodeIds()[f[1]],
                                  elem.nodeIds()[f[2]], elem.nodeIds()[f[3]]};
                    int[] sorted = nids.clone();
                    Arrays.sort(sorted);
                    String key = sorted[0] + "_" + sorted[1] + "_" + sorted[2] + "_" + sorted[3];
                    faceOwners.computeIfAbsent(key, k -> new ArrayList<>()).add(nids);
                }
            } else {
                for (int[] f : TET_FACES) {
                    int[] nids = {elem.nodeIds()[f[0]], elem.nodeIds()[f[1]], elem.nodeIds()[f[2]]};
                    int[] sorted = nids.clone();
                    Arrays.sort(sorted);
                    String key = sorted[0] + "_" + sorted[1] + "_" + sorted[2];
                    faceOwners.computeIfAbsent(key, k -> new ArrayList<>()).add(nids);
                }
            }
        }

        List<Triangle> tris = new ArrayList<>();
        double[] disp = result != null ? result.displacementField : null;
        double[] stress = result != null ? result.nodalStress : null;

        for (List<int[]> owners : faceOwners.values()) {
            if (owners.size() != 1) continue; // only boundary faces
            int[] nids = owners.get(0);
            if (nids.length == 4) {
                // Quad → 2 triangles: [0,1,2] and [0,2,3]
                tris.add(makeTri(mesh, nids[0], nids[1], nids[2], disp, stress));
                tris.add(makeTri(mesh, nids[0], nids[2], nids[3], disp, stress));
            } else {
                tris.add(makeTri(mesh, nids[0], nids[1], nids[2], disp, stress));
            }
        }
        return tris;
    }

    private static Triangle makeTri(Mesh mesh, int a, int b, int c,
                                     double[] disp, double[] stress) {
        Node na = mesh.nodes.get(a), nb = mesh.nodes.get(b), nc = mesh.nodes.get(c);
        double dMag = 0;
        if (disp != null) {
            double dx = (disp[a*3] + disp[b*3] + disp[c*3]) / 3.0;
            double dy = (disp[a*3+1] + disp[b*3+1] + disp[c*3+1]) / 3.0;
            double dz = (disp[a*3+2] + disp[b*3+2] + disp[c*3+2]) / 3.0;
            dMag = Math.sqrt(dx*dx + dy*dy + dz*dz);
        }
        double sVal = stress != null ? (stress[a] + stress[b] + stress[c]) / 3.0 : 0;
        return new Triangle(
                na.x, na.y, na.z, nb.x, nb.y, nb.z, nc.x, nc.y, nc.z,
                dMag, sVal);
    }

    private static void embedMeshData(PrintWriter w, List<Triangle> tris) {
        int n = tris.size();
        double minS = 1e9, maxS = -1e9, minD = 1e9, maxD = -1e9;
        for (Triangle t : tris) {
            if (t.stress < minS) minS = t.stress;
            if (t.stress > maxS) maxS = t.stress;
            if (t.disp < minD) minD = t.disp;
            if (t.disp > maxD) maxD = t.disp;
        }
        double rS = maxS - minS, rD = maxD - minD;
        if (rS < 1e-9) rS = 1;
        if (rD < 1e-9) rD = 1;

        w.printf("const vertices=new Float32Array([");
        for (Triangle t : tris) {
            w.printf(Locale.US, "%.3f,%.3f,%.3f,", t.x1, t.y1, t.z1);
            w.printf(Locale.US, "%.3f,%.3f,%.3f,", t.x2, t.y2, t.z2);
            w.printf(Locale.US, "%.3f,%.3f,%.3f,", t.x3, t.y3, t.z3);
        }
        w.println("]);");

        // Jet colormap function in JS
        w.println("function jet(t){let r,g,b;if(t<0.125){r=0;g=0;b=0.5+4*t;}");
        w.println("else if(t<0.375){r=0;g=4*(t-0.125);b=1;}");
        w.println("else if(t<0.625){r=4*(t-0.375);g=1;b=1-4*(t-0.375);}");
        w.println("else if(t<0.875){r=1;g=1-4*(t-0.625);b=0;}");
        w.println("else{r=1-4*(t-0.875);g=0;b=0;}return [r,g,b];}");

        w.printf("const stressArr=new Float32Array([");
        for (Triangle t : tris) {
            double v = (t.stress - minS) / rS;
            w.printf(Locale.US, "%.4f,%.4f,%.4f,", v, v, v);
        }
        w.println("]);");
        w.println("const stressColors=new Float32Array(stressArr.length);");
        w.println("for(let i=0;i<stressArr.length;i+=3){");
        w.println("const c=jet(stressArr[i]);");
        w.println("stressColors[i]=c[0];stressColors[i+1]=c[1];stressColors[i+2]=c[2];}");

        w.printf("const dispArr=new Float32Array([");
        for (Triangle t : tris) {
            double v = (t.disp - minD) / rD;
            w.printf(Locale.US, "%.4f,%.4f,%.4f,", v, v, v);
        }
        w.println("]);");
        w.println("const dispColors=new Float32Array(dispArr.length);");
        w.println("for(let i=0;i<dispArr.length;i+=3){");
        w.println("const c=jet(dispArr[i]);");
        w.println("dispColors[i]=c[0];dispColors[i+1]=c[1];dispColors[i+2]=c[2];}");

        // Initial legend range
        w.printf(Locale.US, "document.getElementById('legMin').textContent='%.1f';", minS);
        w.printf(Locale.US, "document.getElementById('legMax').textContent='%.1f';", maxS);
    }

    /** Export multi-physics visualization with toggle buttons for each physics field. */
    public static void exportMultiPhysics(Mesh mesh, String title, List<PhysicsData> channels,
                                          String filePath) throws IOException {
        List<Triangle> tris = extractBoundaryTriangles(mesh, null);

        try (PrintWriter w = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(filePath), StandardCharsets.UTF_8))) {

            w.println("<!DOCTYPE html>");
            w.println("<html lang=\"zh\"><head><meta charset=\"UTF-8\">");
            w.printf("<title>%s</title>%n", escapeHtml(title));
            w.println("<style>");
            w.println("body{margin:0;overflow:hidden;font-family:Arial,sans-serif;}");
            w.println("#info{position:absolute;top:15px;left:15px;background:rgba(0,0,0,0.75);");
            w.println("color:#fff;padding:10px 16px;border-radius:8px;font-size:13px;line-height:1.6;}");
            w.println("#controls{position:absolute;top:15px;right:15px;display:flex;flex-direction:column;gap:6px;}");
            w.println("#controls button{padding:10px 16px;border:none;border-radius:6px;cursor:pointer;");
            w.println("font-size:13px;transition:all 0.2s;}");
            w.println("#controls button.active{opacity:1;transform:scale(1.05);font-weight:bold;}");
            w.println("#controls button.inactive{opacity:0.5;}");
            w.println("#legend{position:absolute;bottom:25px;left:50%;transform:translateX(-50%);");
            w.println("background:rgba(0,0,0,0.8);color:#fff;padding:8px 16px;border-radius:8px;");
            w.println("font-size:12px;display:flex;align-items:center;gap:8px;}");
            w.println(".bar{width:200px;height:14px;border-radius:7px;}");
            w.println("</style></head><body>");

            // Info panel
            w.printf("<div id=\"info\"><b>%s</b><br>", escapeHtml(title));
            w.printf("节点: %d | 单元: %d<br>", mesh.nodeCount(), mesh.elementCount());
            w.printf("面片: %d</div>", tris.size());

            // Control buttons
            w.println("<div id=\"controls\">");
            String[] colors = {"#4a90d9","#e67e22","#2ecc71","#9b59b6","#e74c3c","#1abc9c","#f39c12"};
            for (int i = 0; i < channels.size(); i++) {
                PhysicsData ch = channels.get(i);
                w.printf("<button id=\"btn%d\" class=\"%s\" style=\"background:%s;color:#fff;\" onclick=\"switchView(%d)\">%s [%s]</button>%n",
                        i, i == 0 ? "active" : "inactive", colors[i % colors.length], i,
                        escapeHtml(ch.name), escapeHtml(ch.unit));
            }
            w.println("<button style=\"background:#555;color:#fff;\" onclick=\"toggleWireframe()\">线框</button>");
            w.println("</div>");

            // Legend
            w.println("<div id=\"legend\"><span id=\"legLabel\">Von Mises 应力 (MPa)</span>");
            w.println("<span id=\"legMin\">0</span>");
            w.println("<div class=\"bar\" id=\"legBar\" style=\"background:linear-gradient(to right," +
                    "#0000ff,#00ffff,#00ff00,#ffff00,#ff0000)\"></div>");
            w.println("<span id=\"legMax\">1</span></div>");

            // Three.js CDN
            w.println("<script type=\"importmap\">{");
            w.println("\"imports\":{");
            w.println("\"three\":\"https://cdn.jsdelivr.net/npm/three@0.160.0/build/three.module.js\",");
            w.println("\"three/addons/\":\"https://cdn.jsdelivr.net/npm/three@0.160.0/examples/jsm/\"");
            w.println("}}</script>");

            // Main script
            w.println("<script type=\"module\">");
            w.println("import * as THREE from 'three';");
            w.println("import { OrbitControls } from 'three/addons/controls/OrbitControls.js';");

            w.println("const scene = new THREE.Scene();");
            w.println("scene.background = new THREE.Color(0x1a1a2e);");
            w.println("const cam = new THREE.PerspectiveCamera(45, innerWidth/innerHeight, 0.1, 10000);");
            w.println("cam.position.set(200, 150, 300); cam.lookAt(0, 0, 0);");
            w.println("const renderer = new THREE.WebGLRenderer({antialias:true});");
            w.println("renderer.setSize(innerWidth, innerHeight); renderer.setPixelRatio(devicePixelRatio);");
            w.println("document.body.appendChild(renderer.domElement);");
            w.println("const ctrl = new OrbitControls(cam, renderer.domElement);");
            w.println("ctrl.enableDamping = true; ctrl.dampingFactor = 0.1;");

            w.println("scene.add(new THREE.AmbientLight(0x404060, 2.5));");
            w.println("const dl = new THREE.DirectionalLight(0xffffff, 2);");
            w.println("dl.position.set(1, 1.5, 1); scene.add(dl);");
            w.println("scene.add(new THREE.DirectionalLight(0x8899cc, 0.8));");
            w.println("scene.add(new THREE.GridHelper(600, 20, 0x333355, 0x222244));");

            // Wireframe material
            w.println("const wireMat = new THREE.MeshBasicMaterial({color:0x8899aa, wireframe:true, transparent:true, opacity:0.12});");

            // Embed mesh vertices
            w.printf("const vertices=new Float32Array([");
            for (Triangle t : tris) {
                w.printf(Locale.US, "%.3f,%.3f,%.3f,", t.x1, t.y1, t.z1);
                w.printf(Locale.US, "%.3f,%.3f,%.3f,", t.x2, t.y2, t.z2);
                w.printf(Locale.US, "%.3f,%.3f,%.3f,", t.x3, t.y3, t.z3);
            }
            w.println("]);");

            // Jet colormap
            w.println("function jet(t){let r,g,b;if(t<0.125){r=0;g=0;b=0.5+4*t;}");
            w.println("else if(t<0.375){r=0;g=4*(t-0.125);b=1;}");
            w.println("else if(t<0.625){r=4*(t-0.375);g=1;b=1-4*(t-0.375);}");
            w.println("else if(t<0.875){r=1;g=1-4*(t-0.625);b=0;}");
            w.println("else{r=1-4*(t-0.875);g=0;b=0;}return [r,g,b];}");

            // Embed per-channel triangle data and min/max
            w.println("const allChannels = [];");
            for (int ci = 0; ci < channels.size(); ci++) {
                PhysicsData ch = channels.get(ci);
                double[] nodeVals = ch.perNodeValues;
                double minV = 1e9, maxV = -1e9;
                double[] triVals = new double[tris.size()];

                for (int ti = 0; ti < tris.size(); ti++) {
                    Triangle t = tris.get(ti);
                    // Find which 3 nodes this triangle came from
                    double v = 0;
                    if (nodeVals != null) {
                        // Average of 3 corner values; find by coordinate matching
                        double sum = 0; int cnt = 0;
                        for (Triangle cornerMatcher : tris) {
                            if (cornerMatcher == t) break;
                        }
                        // Use the triangle's average of node values — approximate
                        v = (nodeValAt(mesh, nodeVals, t.x1, t.y1, t.z1) +
                             nodeValAt(mesh, nodeVals, t.x2, t.y2, t.z2) +
                             nodeValAt(mesh, nodeVals, t.x3, t.y3, t.z3)) / 3.0;
                    }
                    triVals[ti] = v;
                    if (v < minV) minV = v;
                    if (v > maxV) maxV = v;
                }
                if (maxV - minV < 1e-9) maxV = minV + 1;

                w.printf("%sconst ch%dmin=%.6g,ch%dmax=%.6g;%n", "// "+escapeHtml(ch.name)+"\n",
                        ci, minV, ci, maxV);
                w.printf("const ch%ddata=new Float32Array([", ci);
                for (int ti = 0; ti < tris.size(); ti++) {
                    double v = (triVals[ti] - minV) / (maxV - minV);
                    w.printf(Locale.US, "%.4f,%.4f,%.4f,", v, v, v);
                }
                w.println("]);");
                w.printf("const ch%dcolors=new Float32Array(ch%ddata.length);%n", ci, ci);
                w.printf("for(let i=0;i<ch%ddata.length;i+=3){const c=jet(ch%ddata[i]);ch%dcolors[i]=c[0];ch%dcolors[i+1]=c[1];ch%dcolors[i+2]=c[2];}%n",
                        ci, ci, ci, ci, ci);
                w.printf("allChannels.push({name:'%s',unit:'%s',min:ch%dmin,max:ch%dmax,colors:ch%dcolors});%n",
                        escapeHtml(ch.name), escapeHtml(ch.unit), ci, ci, ci);
            }

            // Build geometry
            w.println("const geo = new THREE.BufferGeometry();");
            w.println("geo.setAttribute('position',new THREE.Float32BufferAttribute(vertices,3));");
            w.println("geo.setAttribute('color',new THREE.Float32BufferAttribute(allChannels[0].colors,3));");
            w.println("geo.computeVertexNormals();");
            w.println("const mat = new THREE.MeshStandardMaterial({vertexColors:true,side:THREE.DoubleSide,");
            w.println("roughness:0.6,metalness:0.1});");
            w.println("const meshObj = new THREE.Mesh(geo, mat); scene.add(meshObj);");

            // Wireframe
            w.println("const wireGeo = new THREE.BufferGeometry();");
            w.println("wireGeo.setAttribute('position',new THREE.Float32BufferAttribute(vertices,3));");
            w.println("const wireObj = new THREE.Mesh(wireGeo, wireMat); scene.add(wireObj);");

            // Switch view function
            w.println("let currentView=0;");
            w.println("window.switchView=function(idx){");
            w.println("currentView=idx;");
            w.println("const ch=allChannels[idx];");
            w.println("geo.setAttribute('color',new THREE.Float32BufferAttribute(ch.colors,3));");
            w.println("geo.attributes.color.needsUpdate=true;");
            w.println("document.getElementById('legLabel').textContent=ch.name+' ('+ch.unit+')';");
            w.println("document.getElementById('legMin').textContent=ch.min.toFixed(3);");
            w.println("document.getElementById('legMax').textContent=ch.max.toFixed(3);");
            w.println("for(let i=0;i<allChannels.length;i++){");
            w.println("const btn=document.getElementById('btn'+i);");
            w.println("btn.className=i===idx?'active':'inactive';");
            w.println("}};");

            // Toggle wireframe
            w.println("window.toggleWireframe=function(){wireObj.visible=!wireObj.visible;};");

            // Init legend
            w.printf("document.getElementById('legLabel').textContent='%s';%n", escapeHtml(channels.get(0).name));
            w.printf("document.getElementById('legMin').textContent=ch%dmin.toFixed(3);%n", 0);
            w.printf("document.getElementById('legMax').textContent=ch%dmax.toFixed(3);%n", 0);

            w.println("function anim(){requestAnimationFrame(anim);ctrl.update();");
            w.println("renderer.render(scene,cam);} anim();");
            w.println("addEventListener('resize',()=>{cam.aspect=innerWidth/innerHeight;");
            w.println("cam.updateProjectionMatrix();renderer.setSize(innerWidth,innerHeight);});");
            w.println("</script></body></html>");
        }
    }

    private static double nodeValAt(Mesh mesh, double[] nodeVals, double x, double y, double z) {
        double best = 0; double bestDist = 1e9;
        for (Node nd : mesh.nodes) {
            double dx = nd.x - x, dy = nd.y - y, dz = nd.z - z;
            double d = dx*dx + dy*dy + dz*dz;
            if (d < bestDist) { bestDist = d; best = nodeVals[nd.id]; }
        }
        return best;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private record Triangle(double x1, double y1, double z1,
                            double x2, double y2, double z2,
                            double x3, double y3, double z3,
                            double disp, double stress) {}
}
