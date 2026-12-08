package com.example.map;

/**
 * Turns a position on the UTAR Kampar campus map picture (Kampar_Campus_Map.pdf)
 * into GPS latitude / longitude, so the markers appear in the right place on the dashboard map.
 *
 * HOW IT WORKS
 *  - Every parking zone and building is stored as a pixel position (x, y) read from the campus map.
 *  - Three "control points" connect the picture to real GPS positions.
 *    From these three points the app works out the latitude / longitude of every other position.
 *
 * The GPS values below were copied from Google Maps for three places that are far apart.
 * To change them: right-click the place in Google Maps, copy its latitude / longitude, paste it below,
 * then uninstall the app (or increase DB_VERSION) so the data is loaded again.
 */
public class CampusMap {

    // { pixel x, pixel y, latitude, longitude }
    private static final double[][] CONTROL_POINTS = {
            {510, 345, 4.340754, 101.137626},   // Dewan Tun Dr Ling Liong Sik
            {800, 790, 4.335536, 101.141101},   // Heritage Hall
            {1005, 392, 4.339741, 101.143066},   // Library
    };

    private static final double[] LAT_COEFFICIENTS = solve(2);
    private static final double[] LON_COEFFICIENTS = solve(3);

    /** Latitude of a position on the campus map picture. */
    public static double latitude(double x, double y) {
        return LAT_COEFFICIENTS[0] + LAT_COEFFICIENTS[1] * x + LAT_COEFFICIENTS[2] * y;
    }

    /** Longitude of a position on the campus map picture. */
    public static double longitude(double x, double y) {
        return LON_COEFFICIENTS[0] + LON_COEFFICIENTS[1] * x + LON_COEFFICIENTS[2] * y;
    }

    // value = c0 + c1 * x + c2 * y   must be true for all three control points
    private static double[] solve(int valueColumn) {

        double[][] m = new double[3][3];

        for (int i = 0; i < 3; i++) {
            m[i][0] = 1;
            m[i][1] = CONTROL_POINTS[i][0];
            m[i][2] = CONTROL_POINTS[i][1];
        }

        double det = determinant(m);

        double[] result = new double[3];

        for (int column = 0; column < 3; column++) {

            double[][] copy = new double[3][3];

            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    copy[i][j] = (j == column) ? CONTROL_POINTS[i][valueColumn] : m[i][j];
                }
            }

            result[column] = determinant(copy) / det;
        }

        return result;
    }

    private static double determinant(double[][] m) {

        return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
                - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
                + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
    }
}
