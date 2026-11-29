package de.prob2.ui.visb.visb3d.cad.convert;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import de.javagl.jgltf.model.GltfConstants;
import de.javagl.jgltf.model.GltfModel;
import de.javagl.jgltf.model.NodeModel;
import de.javagl.jgltf.model.impl.DefaultNodeModel;
import de.javagl.jgltf.model.io.GltfModelWriter;
import de.javagl.jgltf.obj.model.ObjGltfModelCreator;
import de.javagl.obj.FloatTuples;
import de.javagl.obj.Obj;
import de.javagl.obj.ObjFaces;
import de.javagl.obj.ObjWriter;
import de.javagl.obj.Objs;
import de.prob2.ui.visb.visb3d.cad.convert.mesh.TriangleMeshData;

/**
 * Converts {@link TriangleMeshData} into a .glb file.
 * 
 * To do that the {@link TriangleMeshData} is converted into a temporary .obj file, 
 * which is then converted into a .glb file via the jgltf library. 
 * 
 * This has to be done this way because direct glb conversion is not jet supported in jgltf.
 */
public final class GlbBuilder {

	/**
	 * Creates a glTF model of the {@link TriangleMeshData} and saves it into the file 
	 * located at the given {@link Path} parameter.
	 * @param mesh Data that will be saved in a glTF file.
	 * @param outputGlbFile GlTF file that is overwritten.
	 * @throws IOException Because IO issues that can occur when writing in a file.
	 */
	public static void writeGlb(TriangleMeshData mesh, Path outputGlbFile) throws IOException {
		Path tempObjFile = Files.createTempFile("cadconvert", ".obj");
		try {
			writeAsObj(mesh, tempObjFile);
			GltfModel gltfModel = createGltfModel(tempObjFile.toUri());
			renameNodes(gltfModel, mesh.getName());
			new GltfModelWriter().writeBinary(gltfModel, outputGlbFile.toFile());
		} finally {
			Files.deleteIfExists(tempObjFile);
		}
	}

	/**
	 * Creates a glTF model of a {@link Obj File} and saves it into the file 
	 * located at the given {@link Path} parameter.
	 * @param objPath Data that will be saved in a glTF file.
	 * @param outputGlbFile GlTF file that is overwritten.
	 * @throws IOException Because IO issues that can occur when writing in a file.
	 */
	public static void writeGlb(Path objPath, Path outputGlbFile) throws IOException {
		GltfModel gltfModel = createGltfModel(objPath.toUri());
		renameNodes(gltfModel, ConversionUtils.stripExtension(objPath));
		new GltfModelWriter().writeBinary(gltfModel, outputGlbFile.toFile());
	}

	/**
	 * Creates a {@link GltfModel} from a .obj file.
	 */
	private static GltfModel createGltfModel(URI objFileUri) throws IOException {
		ObjGltfModelCreator creator = new ObjGltfModelCreator();
		// GL_UNSIGNED_INT because very big models may occur due use of 
		// tesselation on geometry based CAD formats
		creator.setIndicesComponentType(GltfConstants.GL_UNSIGNED_INT);
		return creator.create(objFileUri);
	}

	private static void renameNodes(GltfModel model, String name) {
		for (NodeModel node : model.getNodeModels()) {
			if (node instanceof DefaultNodeModel defNode) {
				defNode.setName(name); // Should only be called once since there is only one node
			}
		}
	}

	private static void writeAsObj(TriangleMeshData mesh, Path outputObjFile)
			throws IOException {
		Obj obj = Objs.create();

		float[] positions = mesh.getPositions();
		for (int i = 0; i < positions.length; i += 3) {
			obj.addVertex(FloatTuples.create(
				positions[i], positions[i + 1], positions[i + 2]));
		}

		float[] normals = mesh.getNormals();
		for (int i = 0; i < normals.length; i += 3) {
			obj.addNormal(FloatTuples.create(
				normals[i], normals[i + 1], normals[i + 2]));
		}

		int[] indices = mesh.getIndices();
		for (int i = 0; i < indices.length; i += 3) {
			int[] vertexIndices = {indices[i], indices[i + 1], indices[i + 2]};
			// Normalen index = vertex index, since StlParser uses 3 vertices 
			// and 3 normals per polygon (no vertex sharing)
			int[] normalIndices = vertexIndices;
			obj.addFace(ObjFaces.create(vertexIndices, null, normalIndices));
		}

		try (OutputStream out = Files.newOutputStream(outputObjFile)) {
			ObjWriter.write(obj, out);
		}
	}
}
