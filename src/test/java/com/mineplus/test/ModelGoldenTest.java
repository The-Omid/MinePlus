package com.mineplus.test;

import com.mineplus.infrastructure.virtual.BakedCube;
import com.mineplus.infrastructure.virtual.BakedFace;
import com.mineplus.infrastructure.virtual.BbModelImporter;
import com.mineplus.infrastructure.virtual.ModelDisplay;
import com.mineplus.infrastructure.virtual.EmbeddedTexture;
import com.mineplus.infrastructure.virtual.ElementGeometry;
import com.mineplus.infrastructure.virtual.ModelDisplay;
import com.mineplus.infrastructure.virtual.VirtualModel;
import com.mineplus.infrastructure.virtual.VectorAnchor;
import com.mineplus.infrastructure.virtual.animation.AnimationClip;
import com.mineplus.infrastructure.virtual.animation.Keyframe;
import com.mineplus.infrastructure.virtual.animation.VirtualBone;
import com.mineplus.infrastructure.mob.custom.model.MolangExpression;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Characterisation test for the model import pipeline: parses every
 * {@code devtools/models/**}{@code .bbmodel} twice, asserts the two parses are
 * identical, and compares a full canonical snapshot of the result against
 * {@code src/test/resources/golden/models/}. The snapshots pin what the
 * importer produces today so the C4–C6 consolidation can be proven
 * byte-for-byte behaviour preserving.
 *
 * <p>Bootstrapping: when a golden file is missing it is written from the current
 * parse and the runner fails, so the new file shows up for review. Re-run after
 * checking it in. Deliberate behaviour changes are reviewed as a golden diff.
 */
public final class ModelGoldenTest {

    private static final Path MODELS = Path.of("devtools", "models");
    private static final Path GOLDEN = Path.of("src", "test", "resources", "golden", "models");

    public static void main(String[] args) throws Exception {
        List<Path> models;
        try (Stream<Path> walk = Files.walk(MODELS)) {
            models = walk.filter(path -> path.toString().endsWith(".bbmodel")).sorted().toList();
        }
        if (models.isEmpty()) {
            System.out.println("ModelGoldenTest: no .bbmodel files under " + MODELS.toAbsolutePath());
            System.exit(1);
        }

        List<String> failures = new ArrayList<>();
        int created = 0;
        for (Path model : models) {
            String relative = MODELS.relativize(model).toString().replace('\\', '/');
            String name = relative.substring(0, relative.length() - ".bbmodel".length());
            name = name.substring(name.lastIndexOf('/') + 1);

            VirtualModel first = BbModelImporter.parse(name, model.toFile());
            if (first == null) {
                failures.add(relative + ": importer returned null");
                continue;
            }
            VirtualModel second = BbModelImporter.parse(name, model.toFile());
            String expected = snapshot(name, first);
            String again = snapshot(name, second);
            if (!expected.equals(again)) {
                failures.add(relative + ": two parses of the same file differ");
                continue;
            }

            Path golden = GOLDEN.resolve(relative.replace('/', '_') + ".txt");
            if (!Files.exists(golden)) {
                Files.createDirectories(golden.getParent());
                Files.writeString(golden, expected);
                System.out.println("ModelGoldenTest: wrote new golden " + golden
                        + " (review it, then re-run)");
                created++;
                continue;
            }
            String committed = Files.readString(golden);
            if (!committed.equals(expected)) {
                failures.add(relative + ": snapshot differs from " + golden + FIRST_DIFF_MARKER
                        + firstDifference(committed, expected));
            }
        }

        System.out.println("ModelGoldenTest: " + models.size() + " model(s), "
                + created + " new golden file(s), " + failures.size() + " failure(s)");
        for (String failure : failures) {
            System.out.println("  - " + failure);
        }
        if (created > 0) {
            failures.add(created + " golden file(s) were created; review them and re-run");
        }
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static final String FIRST_DIFF_MARKER = "\n      first difference: ";

    private static String firstDifference(String expected, String actual) {
        String[] left = expected.split("\n", -1);
        String[] right = actual.split("\n", -1);
        int max = Math.max(left.length, right.length);
        for (int i = 0; i < max; i++) {
            String a = i < left.length ? left[i] : "<missing line>";
            String b = i < right.length ? right[i] : "<missing line>";
            if (!a.equals(b)) {
                return "line " + (i + 1) + " golden=" + a + " actual=" + b;
            }
        }
        return "<no line differs; trailing bytes differ>";
    }

    static String snapshot(String name, VirtualModel model) {
        StringBuilder out = new StringBuilder();
        out.append("model ").append(name).append('\n');
        out.append("format ").append(model.modelFormat()).append('\n');
        out.append("itemParent ").append(model.itemParent()).append('\n');
        out.append("resolution ").append(model.resolution().width()).append('x')
                .append(model.resolution().height()).append('\n');

        TreeMap<String, String> textures = new TreeMap<>(model.textureMappings());
        out.append("textures ").append(textures.size()).append('\n');
        textures.forEach((key, value) -> out.append("  texture ").append(key).append(" = ")
                .append(value).append('\n'));

        TreeMap<String, EmbeddedTexture> embedded = new TreeMap<>(model.embeddedTextures());
        out.append("embedded ").append(embedded.size()).append('\n');
        embedded.forEach((key, texture) -> out.append("  embedded ").append(key)
                .append(" declared=").append(texture.declaredPath())
                .append(" size=").append(texture.width()).append('x').append(texture.height())
                .append(" bytes=").append(texture.png() == null ? 0 : texture.png().length)
                .append('\n'));

        ModelDisplay display = model.display();
        TreeMap<String, ModelDisplay.Transform> contexts = new TreeMap<>(display.contexts());
        out.append("display ").append(contexts.size()).append('\n');
        contexts.forEach((context, transform) -> out.append("  display ").append(context)
                .append(" rot=").append(vec(transform.rotation()))
                .append(" trans=").append(vec(transform.translation()))
                .append(" scale=").append(vec(transform.scale()))
                .append('\n'));

        out.append("anchors ").append(model.anchors().size()).append('\n');
        for (VectorAnchor anchor : model.anchors()) {
            out.append("  anchor ").append(anchor.name()).append(" offset=").append(vec(anchor.offset()))
                    .append(" rot=").append(quat(anchor.rotation())).append('\n');
        }

        out.append("bones ").append(model.bones().size()).append('\n');
        for (int i = 0; i < model.bones().size(); i++) {
            VirtualBone bone = model.bones().get(i);
            out.append("  bone ").append(i).append(' ').append(bone.name())
                    .append(" uuid=").append(bone.uuid())
                    .append(" parent=").append(bone.parentIndex())
                    .append(" pivot=").append(vec(bone.pivot()))
                    .append(" children=").append(bone.childIndices())
                    .append('\n');
        }

        out.append("cubes ").append(model.cubes().size()).append('\n');
        for (BakedCube cube : model.cubes()) {
            out.append("  cube ").append(cube.name())
                    .append(" bone=").append(cube.boneIndex())
                    .append(" trans=").append(vec(cube.translation()))
                    .append(" left=").append(quat(cube.leftRotation()))
                    .append(" scale=").append(vec(cube.scale()))
                    .append(" right=").append(quat(cube.rightRotation()))
                    .append(" texture=").append(cube.primaryTexture())
                    .append(" light=").append(cube.lightEmission()).append('\n');
            ElementGeometry geometry = cube.geometry();
            if (geometry != null) {
                out.append("    geometry from=").append(vec(geometry.from()))
                        .append(" to=").append(vec(geometry.to()))
                        .append(" origin=").append(vec(geometry.origin()))
                        .append(" rotation=").append(vec(geometry.rotation()))
                        .append(" rescale=").append(geometry.rescale()).append('\n');
            }
            TreeMap<String, BakedFace> faces = new TreeMap<>();
            cube.faces().forEach((face, baked) -> faces.put(face.name(), baked));
            faces.forEach((face, baked) -> out.append("    face ").append(face)
                    .append(" uv=").append(f(baked.u1())).append(',').append(f(baked.v1()))
                    .append(',').append(f(baked.u2())).append(',').append(f(baked.v2()))
                    .append(" rot=").append(baked.rotation())
                    .append(" ref=").append(baked.textureReference())
                    .append(" tex=").append(baked.textureName())
                    .append('\n'));
        }

        List<AnimationClip> clips = new ArrayList<>(model.animations());
        clips.sort(Comparator.comparing(AnimationClip::name));
        out.append("animations ").append(clips.size()).append('\n');
        for (AnimationClip clip : clips) {
            out.append("  anim ").append(clip.name()).append(" loop=").append(clip.loop())
                    .append(" length=").append(f(clip.length())).append('\n');
            TreeMap<String, AnimationClip.BoneAnimation> animators = new TreeMap<>(clip.animators());
            animators.forEach((bone, track) -> {
                out.append("    animator ").append(bone).append('\n');
                appendTrack(out, "rotation", track.rotation());
                appendTrack(out, "position", track.position());
                appendTrack(out, "scale", track.scale());
            });
        }
        return out.toString();
    }

    private static void appendTrack(StringBuilder out, String channel, List<Keyframe> frames) {
        for (Keyframe frame : frames) {
            out.append("      ").append(channel).append(" t=").append(f(frame.time()))
                    .append(" value=").append(f(frame.x())).append(',').append(f(frame.y()))
                    .append(',').append(f(frame.z()))
                    .append(" interp=").append(frame.interpolation());
            MolangExpression[] expressions = frame.expressions();
            if (expressions != null) {
                out.append(" expr=");
                for (int i = 0; i < expressions.length; i++) {
                    if (i > 0) {
                        out.append(',');
                    }
                    MolangExpression expression = expressions[i];
                    if (expression == null) {
                        out.append("-");
                    } else {
                        out.append('e').append(f(expression.eval(0.25f, 1.0f)))
                                .append(expression.usesUnknownVariables() ? '!' : '+');
                    }
                }
            }
            out.append('\n');
        }
    }

    private static String f(float value) {
        return Float.toString(value);
    }

    private static String vec(org.joml.Vector3f vector) {
        return "(" + f(vector.x) + "," + f(vector.y) + "," + f(vector.z) + ")";
    }

    private static String quat(org.joml.Quaternionf quaternion) {
        return "(" + f(quaternion.x) + "," + f(quaternion.y) + "," + f(quaternion.z)
                + "," + f(quaternion.w) + ")";
    }

    private ModelGoldenTest() {
    }
}
