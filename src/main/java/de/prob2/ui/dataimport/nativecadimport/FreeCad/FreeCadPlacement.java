package de.prob2.ui.dataimport.nativecadimport.FreeCad;

import org.xml.sax.Attributes;

/** Mirrors FreeCAD's Base::Placement.
 * From https://github.com/FreeCAD/FreeCAD/blob/main/src/Base/Placement.cpp
 */
final class FreeCadPlacement {
    static final FreeCadPlacement IDENTITY =
            new FreeCadPlacement(new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}}, new double[3]);

    private final double[][] rotation;
    private final double[] position;

    private FreeCadPlacement(double[][] rotation, double[] position) {
        this.rotation = rotation;
        this.position = position;
    }

    /** 
     * Reads {@code <PropertyPlacement Px Py Pz Q0 Q1 Q2 Q3 .../>}; Q0..Q3 = quaternion (x, y, z, w). 
     * */
    static FreeCadPlacement fromAttributes(Attributes a) {
        double x = Double.parseDouble(a.getValue("Q0"));
        double y = Double.parseDouble(a.getValue("Q1"));
        double z = Double.parseDouble(a.getValue("Q2"));
        double w = Double.parseDouble(a.getValue("Q3"));
        // Normalize Quaternion
        double n = Math.sqrt(x * x + y * y + z * z + w * w);
        x /= n;
        y /= n;
        z /= n;
        w /= n;
        double[][] rot = {
                { 1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w) },
                { 2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w) },
                { 2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y) } };
        double[] pos = { Double.parseDouble(a.getValue("Px")),
                Double.parseDouble(a.getValue("Py")),
                Double.parseDouble(a.getValue("Pz")) };
        return new FreeCadPlacement(rot, pos);
    }

    /** Multiplies this placement by another placement in place and returns it. */
    FreeCadPlacement multiply(FreeCadPlacement other) {
        double[][] resultRotation = new double[3][3];
        double[] resultPosition = new double[3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++)
                for (int k = 0; k < 3; k++)
                    resultRotation[i][j] += rotation[i][k] * other.rotation[k][j];
            resultPosition[i] = position[i];
            for (int k = 0; k < 3; k++)
                resultPosition[i] += rotation[i][k] * other.position[k];
        }
        return new FreeCadPlacement(resultRotation, resultPosition);
    }

    /** Inverses this placement by another placement in place and returns it. */
    FreeCadPlacement inverse() {
        double[][] reversedRotation = new double[3][3];
        double[] reversedPosition = new double[3];
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                reversedRotation[i][j] = rotation[j][i];
        for (int i = 0; i < 3; i++)
            for (int k = 0; k < 3; k++)
                reversedPosition[i] -= reversedRotation[i][k] * position[k];
        return new FreeCadPlacement(reversedRotation, reversedPosition);
    }

    /** Rotation about Z in degrees: direction of the X axis in the XY plane. */
    double zRotationDegrees() {
        return Math.toDegrees(Math.atan2(rotation[1][0], rotation[0][0]));
    }
}