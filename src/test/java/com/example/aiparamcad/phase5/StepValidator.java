package com.example.aiparamcad.phase5;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * Validates structural integrity of exported STEP files:
 * - All entity references resolve
 * - Topology chains are complete
 * - Required surface types present for each model
 */
class StepValidator {

    static class Result {
        final List<String> errors = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        final Map<String, Integer> entityCounts = new LinkedHashMap<>();

        boolean isValid() { return errors.isEmpty(); }
    }

    static Result validate(String filePath) throws Exception {
        String content = Files.readString(Path.of(filePath));
        return validateContent(content);
    }

    static Result validateContent(String content) {
        Result r = new Result();
        Map<Integer, String> entities = new LinkedHashMap<>();
        Map<Integer, String> entityTypes = new LinkedHashMap<>();

        for (String line : content.split("\n")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("ISO") || line.startsWith("HEADER")
                    || line.startsWith("FILE_") || line.startsWith("ENDSEC")
                    || line.startsWith("END-ISO") || line.startsWith("DATA")) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) continue;
            try {
                int id = Integer.parseInt(line.substring(1, eq).trim());
                String afterEq = line.substring(eq + 1).trim();
                String type;
                if (afterEq.startsWith("(")) {
                    // Complex entity like (LENGTH_UNIT() NAMED_UNIT(*) ...)
                    type = extractComplexType(afterEq);
                } else {
                    int paren = afterEq.indexOf('(');
                    type = paren > 0 ? afterEq.substring(0, paren).trim() : afterEq;
                }
                entities.put(id, line);
                entityTypes.put(id, type);
            } catch (NumberFormatException ignored) {}
        }

        r.entityCounts.put("TOTAL", entities.size());
        for (String type : entityTypes.values()) {
            r.entityCounts.merge(type, 1, Integer::sum);
        }

        // ---- Check: every referenced ID exists ----
        Pattern refPattern = Pattern.compile("#(\\d+)");
        for (var entry : entities.entrySet()) {
            int id = entry.getKey();
            String line = entry.getValue();
            Matcher m = refPattern.matcher(line);
            while (m.find()) {
                int refId = Integer.parseInt(m.group(1));
                if (refId == id) continue; // self-reference in definition
                if (!entities.containsKey(refId)) {
                    r.errors.add("#" + id + " (" + entityTypes.get(id)
                            + ") references undefined #" + refId);
                }
            }
        }

        // ---- Check: CLOSED_SHELL exists and references ADVANCED_FACEs ----
        Integer shellId = findFirstByType(entityTypes, "CLOSED_SHELL");
        if (shellId == null) {
            r.errors.add("Missing CLOSED_SHELL");
        } else {
            List<Integer> faceRefs = extractRefs(entities.get(shellId), shellId);
            if (faceRefs.isEmpty()) {
                r.errors.add("CLOSED_SHELL #" + shellId + " has no face references");
            }
            for (int fid : faceRefs) {
                String ftype = entityTypes.get(fid);
                if (!"ADVANCED_FACE".equals(ftype)) {
                    r.errors.add("CLOSED_SHELL refs #" + fid + " which is "
                            + ftype + " (expected ADVANCED_FACE)");
                }
            }
            r.warnings.add("CLOSED_SHELL has " + faceRefs.size() + " faces");
        }

        // ---- Check: MANIFOLD_SOLID_BREP exists and references CLOSED_SHELL ----
        Integer solidId = findFirstByType(entityTypes, "MANIFOLD_SOLID_BREP");
        if (solidId == null) {
            r.errors.add("Missing MANIFOLD_SOLID_BREP");
        } else {
            List<Integer> refs = extractRefs(entities.get(solidId), solidId);
            if (refs.size() != 1 || !"CLOSED_SHELL".equals(entityTypes.get(refs.get(0)))) {
                r.errors.add("MANIFOLD_SOLID_BREP should reference exactly one CLOSED_SHELL");
            }
        }

        // ---- Check: FACE_OUTER_BOUND / FACE_BOUND reference EDGE_LOOP ----
        for (var entry : entityTypes.entrySet()) {
            String type = entry.getValue();
            if (!type.equals("FACE_OUTER_BOUND") && !type.equals("FACE_BOUND")) continue;
            int id = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(id), id);
            boolean hasLoop = refs.stream().anyMatch(ref -> "EDGE_LOOP".equals(entityTypes.get(ref)));
            if (!hasLoop) {
                r.errors.add(type + " #" + id + " does not reference an EDGE_LOOP");
            }
        }

        // ---- Check: EDGE_LOOP references ORIENTED_EDGEs ----
        for (var entry : entityTypes.entrySet()) {
            if (!"EDGE_LOOP".equals(entry.getValue())) continue;
            int lid = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(lid), lid);
            if (refs.isEmpty()) {
                r.warnings.add("EDGE_LOOP #" + lid + " is empty");
                continue;
            }
            for (int rid : refs) {
                if (!"ORIENTED_EDGE".equals(entityTypes.get(rid))) {
                    r.errors.add("EDGE_LOOP #" + lid + " refs #" + rid
                            + " (" + entityTypes.get(rid) + ") expected ORIENTED_EDGE");
                }
            }
        }

        // ---- Check: ORIENTED_EDGE references EDGE_CURVE ----
        for (var entry : entityTypes.entrySet()) {
            if (!"ORIENTED_EDGE".equals(entry.getValue())) continue;
            int oeid = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(oeid), oeid);
            // ORIENTED_EDGE('',*,*,#edge,.T./.F.) — only #edge is a real entity ref
            if (refs.isEmpty()) {
                r.errors.add("ORIENTED_EDGE #" + oeid + " has no EDGE_CURVE reference");
                continue;
            }
            int edgeRef = refs.get(0); // first (and only) real ref is the edge
            if (!"EDGE_CURVE".equals(entityTypes.get(edgeRef))) {
                r.errors.add("ORIENTED_EDGE #" + oeid + " refs #" + edgeRef
                        + " (" + entityTypes.get(edgeRef) + ") expected EDGE_CURVE");
            }
        }

        // ---- Check: EDGE_CURVE references VERTEX_POINTs + curve ----
        for (var entry : entityTypes.entrySet()) {
            if (!"EDGE_CURVE".equals(entry.getValue())) continue;
            int eid = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(eid), eid);
            if (refs.size() < 3) {
                r.errors.add("EDGE_CURVE #" + eid + " has too few references ("
                        + refs.size() + ")");
                continue;
            }
            if (!"VERTEX_POINT".equals(entityTypes.get(refs.get(0)))) {
                r.errors.add("EDGE_CURVE #" + eid + " start ref #" + refs.get(0)
                        + " is " + entityTypes.get(refs.get(0)) + " not VERTEX_POINT");
            }
            if (!"VERTEX_POINT".equals(entityTypes.get(refs.get(1)))) {
                r.errors.add("EDGE_CURVE #" + eid + " end ref #" + refs.get(1)
                        + " is " + entityTypes.get(refs.get(1)) + " not VERTEX_POINT");
            }
            String curveType = entityTypes.get(refs.get(2));
            if (curveType == null || (!curveType.equals("CIRCLE") && !curveType.equals("LINE"))) {
                r.errors.add("EDGE_CURVE #" + eid + " curve ref #" + refs.get(2)
                        + " is " + curveType + " (expected CIRCLE/LINE)");
            }
        }

        // ---- Check: VERTEX_POINT references CARTESIAN_POINT ----
        for (var entry : entityTypes.entrySet()) {
            if (!"VERTEX_POINT".equals(entry.getValue())) continue;
            int vid = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(vid), vid);
            if (refs.size() != 1 || !"CARTESIAN_POINT".equals(entityTypes.get(refs.get(0)))) {
                r.errors.add("VERTEX_POINT #" + vid + " should reference one CARTESIAN_POINT, got "
                        + refs.size() + " refs: " + refs);
            }
        }

        // ---- Check: surface types have proper axis placement ----
        for (var entry : entityTypes.entrySet()) {
            String type = entry.getValue();
            if (!type.endsWith("_SURFACE") && !type.equals("PLANE")) continue;
            int sid = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(sid), sid);
            if (refs.isEmpty()) {
                r.errors.add(type + " #" + sid + " has no references");
                continue;
            }
            String axisType = entityTypes.get(refs.get(0));
            if (!"AXIS2_PLACEMENT_3D".equals(axisType)) {
                r.warnings.add(type + " #" + sid + " first ref #" + refs.get(0)
                        + " is " + axisType + " (expected AXIS2_PLACEMENT_3D)");
            }
        }

        // ---- Check: AXIS2_PLACEMENT_3D references point + direction ----
        for (var entry : entityTypes.entrySet()) {
            if (!"AXIS2_PLACEMENT_3D".equals(entry.getValue())) continue;
            int aid = entry.getKey();
            List<Integer> refs = extractRefs(entities.get(aid), aid);
            if (refs.size() < 2) {
                r.errors.add("AXIS2_PLACEMENT_3D #" + aid + " has too few references ("
                        + refs.size() + ")");
                continue;
            }
            if (!"CARTESIAN_POINT".equals(entityTypes.get(refs.get(0)))) {
                r.errors.add("AXIS2_PLACEMENT_3D #" + aid + " first ref #" + refs.get(0)
                        + " is " + entityTypes.get(refs.get(0)) + " not CARTESIAN_POINT");
            }
            if (!"DIRECTION".equals(entityTypes.get(refs.get(1)))) {
                r.errors.add("AXIS2_PLACEMENT_3D #" + aid + " second ref #" + refs.get(1)
                        + " is " + entityTypes.get(refs.get(1)) + " not DIRECTION");
            }
        }

        return r;
    }

    /** Extract type name from complex entity like (LENGTH_UNIT() NAMED_UNIT(*) SI_UNIT(...)) */
    private static String extractComplexType(String s) {
        StringBuilder sb = new StringBuilder();
        Matcher m = Pattern.compile("(\\w+)\\s*\\(").matcher(s);
        while (m.find()) {
            if (!sb.isEmpty()) sb.append('|');
            sb.append(m.group(1));
        }
        return !sb.isEmpty() ? "COMPLEX(" + sb + ")" : "COMPLEX";
    }

    private static Integer findFirstByType(Map<Integer, String> types, String target) {
        for (var entry : types.entrySet()) {
            if (target.equals(entry.getValue())) return entry.getKey();
        }
        return null;
    }

    /** Extract all #N references from a STEP entity line, excluding the entity's own ID */
    static List<Integer> extractRefs(String line, int excludeId) {
        List<Integer> refs = new ArrayList<>();
        Matcher m = Pattern.compile("#(\\d+)").matcher(line);
        while (m.find()) {
            int rid = Integer.parseInt(m.group(1));
            if (rid != excludeId) refs.add(rid);
        }
        return refs;
    }
}
