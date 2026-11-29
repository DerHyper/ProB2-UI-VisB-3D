package de.prob2.ui.visb.visb3d.cad.convert.mesh;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.prob2.ui.visb.visb3d.cad.convert.CadToGlbConverter;
import de.prob2.ui.visb.visb3d.cad.convert.ConversionResult.FileHierarchyPersistenceLevel;
import de.prob2.ui.visb.visb3d.cad.convert.ConversionUtils;
import de.prob2.ui.visb.visb3d.cad.convert.GlbBuilder;

/**
 * A {@link CadToGlbConverter} for all mesh based file formats (e.g. STL, OBJ, ...).
 * <br>
 * Mesh files are parsed into {@link TriangleMeshData} using a {@link MeshParser}
 * that matches the file format. 
 * The resulting {@link TriangleMeshData} is then exported into a .glb file using
 * the {@link GlbBuilder}.
 * <br>
 * To add a new mesh file format (e.g. OBJ) a new {@link MeshParser} must be 
 * implemented and registered in the constructor.
 */
public final class MeshFileToGlbConverter implements CadToGlbConverter {

	/**
	 * Maps file extention strings (e.g. "stl", "obj") to 
	 * registered {@link MeshParser}. 
	 */
	private final Map<String, MeshParser> parsersByExtension = new HashMap<>();
	private final String OBJ_EXTENSION = "obj";

	public MeshFileToGlbConverter() {
		parsersByExtension.put("stl", new StlMeshParser());
		// Register other mesh file formats (e.g. "3mf") HERE:
		// parsersByExtension.put("3mf", new 3mfMeshParser());
		
		// There is no obj parser, because obj can be directly parsed
		// into GLTF by the JGLTF package. 
	}

	@Override
	public boolean supports(String fileExtensionLowerCase) {
		return supportedFileExtensions().contains(fileExtensionLowerCase);
	}

	@Override
	public Path convert(Path inputFile, Path outputDirectory) throws IOException {
		String extension = ConversionUtils.extractExtension(inputFile);
		
		if (extension.equals(OBJ_EXTENSION) )
		{
			String baseName = ConversionUtils.stripExtension(inputFile.getFileName().toString());
			Path outputFile = outputDirectory.resolve(baseName + ".glb");
			GlbBuilder.writeGlb(inputFile, outputFile);
			return outputFile;
		}
		
		MeshParser parser = parsersByExtension.get(extension);
		if (parser == null) {
			throw new IllegalArgumentException(
					"No MeshParser registered for ." + extension + " files");
		}

		TriangleMeshData mesh = parser.parse(inputFile);

		String baseName = ConversionUtils.stripExtension(inputFile.getFileName().toString());
		Path outputFile = outputDirectory.resolve(baseName + ".glb");
		GlbBuilder.writeGlb(mesh, outputFile);
		return outputFile;
	}

	@Override
	public List<String> supportedFileExtensions() {
		List<String> supportedExtension = new ArrayList<>(parsersByExtension.keySet());
		supportedExtension.add(OBJ_EXTENSION);
		return supportedExtension;
	}

	@Override
	public FileHierarchyPersistenceLevel hierarchyPersistence(Path inputFile) {
		String extension = ConversionUtils.extractExtension(inputFile);
		switch (extension) {
			case "stl":
				return FileHierarchyPersistenceLevel.NONE;
			case "obj":
				return FileHierarchyPersistenceLevel.SOME;
			default:
				throw new IllegalArgumentException("No MeshParser registered for ." + extension + " files");
		}
	}
}