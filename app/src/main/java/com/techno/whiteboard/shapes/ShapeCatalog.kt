package com.techno.whiteboard.shapes

import android.content.Context
import com.techno.whiteboard.model.ShapeType
import org.json.JSONObject

enum class ShapeCategory {
    FREQUENT,
    TWO_D,
    LINES,
    THREE_D,
    MATH
}

data class ShapeCatalogItem(
    val id: String,
    val label: String,
    val category: ShapeCategory,
    val shapeType: ShapeType,
    val customShapeId: String? = null
)

/**
 * Master catalog of 200+ geometric, line/arrow, 3D solid, and math/diagram shapes
 * (50+ per category) plus Frequently Used tracking.
 */
object ShapeCatalog {

    private const val PREFS_NAME = "techno_whiteboard_prefs"
    private const val KEY_USAGE_COUNTS = "shape_usage_counts_json"

    val twoDShapes: List<ShapeCatalogItem> = listOf(
        ShapeCatalogItem("RECTANGLE", "Rect", ShapeCategory.TWO_D, ShapeType.RECTANGLE),
        ShapeCatalogItem("SQUARE", "Square", ShapeCategory.TWO_D, ShapeType.SQUARE),
        ShapeCatalogItem("ROUNDED_RECTANGLE", "Round Rect", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE),
        ShapeCatalogItem("ROUNDED_SQUARE", "Round Sq", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "ROUNDED_SQUARE"),
        ShapeCatalogItem("CIRCLE", "Circle", ShapeCategory.TWO_D, ShapeType.CIRCLE),
        ShapeCatalogItem("OVAL", "Oval", ShapeCategory.TWO_D, ShapeType.CIRCLE, "OVAL"),
        ShapeCatalogItem("SEMICIRCLE", "Semicircle", ShapeCategory.TWO_D, ShapeType.CIRCLE, "SEMICIRCLE"),
        ShapeCatalogItem("QUARTER_CIRCLE", "Quarter", ShapeCategory.TWO_D, ShapeType.CIRCLE, "QUARTER_CIRCLE"),
        ShapeCatalogItem("CRESCENT", "Crescent", ShapeCategory.TWO_D, ShapeType.CIRCLE, "CRESCENT"),
        ShapeCatalogItem("TRIANGLE", "Triangle", ShapeCategory.TWO_D, ShapeType.TRIANGLE),
        ShapeCatalogItem("RIGHT_TRIANGLE", "Right Tri", ShapeCategory.TWO_D, ShapeType.RIGHT_TRIANGLE),
        ShapeCatalogItem("ISOSCELES_TRIANGLE", "Isosceles", ShapeCategory.TWO_D, ShapeType.TRIANGLE, "ISOSCELES_TRIANGLE"),
        ShapeCatalogItem("OBTUSE_TRIANGLE", "Obtuse Tri", ShapeCategory.TWO_D, ShapeType.TRIANGLE, "OBTUSE_TRIANGLE"),
        ShapeCatalogItem("DIAMOND", "Diamond", ShapeCategory.TWO_D, ShapeType.DIAMOND),
        ShapeCatalogItem("PARALLELOGRAM", "Parallel", ShapeCategory.TWO_D, ShapeType.PARALLELOGRAM),
        ShapeCatalogItem("TRAPEZOID", "Trapezoid", ShapeCategory.TWO_D, ShapeType.TRAPEZOID),
        ShapeCatalogItem("KITE", "Kite", ShapeCategory.TWO_D, ShapeType.DIAMOND, "KITE"),
        ShapeCatalogItem("PENTAGON", "Pentagon", ShapeCategory.TWO_D, ShapeType.PENTAGON),
        ShapeCatalogItem("HEXAGON", "Hexagon", ShapeCategory.TWO_D, ShapeType.HEXAGON),
        ShapeCatalogItem("HEPTAGON", "Heptagon", ShapeCategory.TWO_D, ShapeType.HEXAGON, "HEPTAGON"),
        ShapeCatalogItem("OCTAGON", "Octagon", ShapeCategory.TWO_D, ShapeType.HEXAGON, "OCTAGON"),
        ShapeCatalogItem("NONAGON", "Nonagon", ShapeCategory.TWO_D, ShapeType.HEXAGON, "NONAGON"),
        ShapeCatalogItem("DECAGON", "Decagon", ShapeCategory.TWO_D, ShapeType.HEXAGON, "DECAGON"),
        ShapeCatalogItem("STAR_4", "4-Star", ShapeCategory.TWO_D, ShapeType.STAR, "STAR_4"),
        ShapeCatalogItem("STAR", "5-Star", ShapeCategory.TWO_D, ShapeType.STAR),
        ShapeCatalogItem("STAR_6", "6-Star", ShapeCategory.TWO_D, ShapeType.STAR, "STAR_6"),
        ShapeCatalogItem("STAR_8", "8-Star", ShapeCategory.TWO_D, ShapeType.STAR, "STAR_8"),
        ShapeCatalogItem("STARBURST", "Burst", ShapeCategory.TWO_D, ShapeType.STAR, "STARBURST"),
        ShapeCatalogItem("HEART", "Heart", ShapeCategory.TWO_D, ShapeType.HEART),
        ShapeCatalogItem("SHIELD", "Shield", ShapeCategory.TWO_D, ShapeType.PENTAGON, "SHIELD"),
        ShapeCatalogItem("RIBBON", "Ribbon", ShapeCategory.TWO_D, ShapeType.RECTANGLE, "RIBBON"),
        ShapeCatalogItem("CROWN", "Crown", ShapeCategory.TWO_D, ShapeType.PENTAGON, "CROWN"),
        ShapeCatalogItem("DROPLET", "Droplet", ShapeCategory.TWO_D, ShapeType.CIRCLE, "DROPLET"),
        ShapeCatalogItem("LEAF", "Leaf", ShapeCategory.TWO_D, ShapeType.CIRCLE, "LEAF"),
        ShapeCatalogItem("CLOUD", "Cloud", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "CLOUD"),
        ShapeCatalogItem("CAPSULE", "Capsule", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "CAPSULE"),
        ShapeCatalogItem("PLUS_SIGN", "Plus", ShapeCategory.TWO_D, ShapeType.RECTANGLE, "PLUS_SIGN"),
        ShapeCatalogItem("CROSS_MARK", "Cross", ShapeCategory.TWO_D, ShapeType.LINE, "CROSS_MARK"),
        ShapeCatalogItem("CHECKMARK", "Check", ShapeCategory.TWO_D, ShapeType.LINE, "CHECKMARK"),
        ShapeCatalogItem("SPEECH_BUBBLE_RECT", "Callout", ShapeCategory.TWO_D, ShapeType.RECTANGLE, "SPEECH_BUBBLE_RECT"),
        ShapeCatalogItem("SPEECH_BUBBLE_ROUND", "Speech", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "SPEECH_BUBBLE_ROUND"),
        ShapeCatalogItem("THOUGHT_BUBBLE", "Thought", ShapeCategory.TWO_D, ShapeType.CIRCLE, "THOUGHT_BUBBLE"),
        ShapeCatalogItem("LIGHTNING_BOLT", "Bolt", ShapeCategory.TWO_D, ShapeType.TRIANGLE, "LIGHTNING_BOLT"),
        ShapeCatalogItem("WARNING_TRIANGLE", "Warning", ShapeCategory.TWO_D, ShapeType.TRIANGLE, "WARNING_TRIANGLE"),
        ShapeCatalogItem("INFO_CIRCLE", "Info", ShapeCategory.TWO_D, ShapeType.CIRCLE, "INFO_CIRCLE"),
        ShapeCatalogItem("LOCK_ICON", "Lock", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "LOCK_ICON"),
        ShapeCatalogItem("FLOW_PROCESS", "Process", ShapeCategory.TWO_D, ShapeType.RECTANGLE, "FLOW_PROCESS"),
        ShapeCatalogItem("FLOW_DECISION", "Decision", ShapeCategory.TWO_D, ShapeType.DIAMOND, "FLOW_DECISION"),
        ShapeCatalogItem("FLOW_TERMINATOR", "Start/End", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "FLOW_TERMINATOR"),
        ShapeCatalogItem("FLOW_DOCUMENT", "Document", ShapeCategory.TWO_D, ShapeType.RECTANGLE, "FLOW_DOCUMENT"),
        ShapeCatalogItem("FLOW_DELAY", "Delay", ShapeCategory.TWO_D, ShapeType.ROUNDED_RECTANGLE, "FLOW_DELAY"),
        ShapeCatalogItem("FLOW_OFF_PAGE", "Off-Page", ShapeCategory.TWO_D, ShapeType.PENTAGON, "FLOW_OFF_PAGE")
    )

    val lineShapes: List<ShapeCatalogItem> = listOf(
        ShapeCatalogItem("LINE", "Line", ShapeCategory.LINES, ShapeType.LINE),
        ShapeCatalogItem("DASHED_LINE", "Dashed", ShapeCategory.LINES, ShapeType.DASHED_LINE),
        ShapeCatalogItem("DOTTED_LINE", "Dotted", ShapeCategory.LINES, ShapeType.DASHED_LINE, "DOTTED_LINE"),
        ShapeCatalogItem("RAY", "Ray", ShapeCategory.LINES, ShapeType.ARROW, "RAY"),
        ShapeCatalogItem("ARROW", "Arrow", ShapeCategory.LINES, ShapeType.ARROW),
        ShapeCatalogItem("DOUBLE_ARROW", "2-Arrow", ShapeCategory.LINES, ShapeType.DOUBLE_ARROW),
        ShapeCatalogItem("CURVED_ARROW", "Curved", ShapeCategory.LINES, ShapeType.CURVED_ARROW),
        ShapeCatalogItem("CURVED_DOUBLE_ARROW", "Curve 2x", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "CURVED_DOUBLE_ARROW"),
        ShapeCatalogItem("RETURN_ARROW", "U-Turn", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "RETURN_ARROW"),
        ShapeCatalogItem("ZIGZAG_LINE", "Zigzag", ShapeCategory.LINES, ShapeType.LINE, "ZIGZAG_LINE"),
        ShapeCatalogItem("WAVE_LINE", "Wave", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "WAVE_LINE"),
        ShapeCatalogItem("ELBOW_CONNECTOR", "Elbow", ShapeCategory.LINES, ShapeType.LINE, "ELBOW_CONNECTOR"),
        ShapeCatalogItem("STEP_ARROW", "Step Arr", ShapeCategory.LINES, ShapeType.ARROW, "STEP_ARROW"),
        ShapeCatalogItem("BLOCK_ARROW_RIGHT", "Blk Right", ShapeCategory.LINES, ShapeType.ARROW, "BLOCK_ARROW_RIGHT"),
        ShapeCatalogItem("BLOCK_ARROW_LEFT", "Blk Left", ShapeCategory.LINES, ShapeType.ARROW, "BLOCK_ARROW_LEFT"),
        ShapeCatalogItem("BLOCK_ARROW_UP", "Blk Up", ShapeCategory.LINES, ShapeType.ARROW, "BLOCK_ARROW_UP"),
        ShapeCatalogItem("BLOCK_ARROW_DOWN", "Blk Down", ShapeCategory.LINES, ShapeType.ARROW, "BLOCK_ARROW_DOWN"),
        ShapeCatalogItem("CHEVRON_RIGHT", "Chevron", ShapeCategory.LINES, ShapeType.ARROW, "CHEVRON_RIGHT"),
        ShapeCatalogItem("CURLY_BRACE_LEFT", "Brace {", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "CURLY_BRACE_LEFT"),
        ShapeCatalogItem("CURLY_BRACE_RIGHT", "Brace }", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "CURLY_BRACE_RIGHT"),
        ShapeCatalogItem("SQUARE_BRACKET_LEFT", "Bracket [", ShapeCategory.LINES, ShapeType.LINE, "SQUARE_BRACKET_LEFT"),
        ShapeCatalogItem("SQUARE_BRACKET_RIGHT", "Bracket ]", ShapeCategory.LINES, ShapeType.LINE, "SQUARE_BRACKET_RIGHT"),
        ShapeCatalogItem("PAREN_LEFT", "Paren (", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "PAREN_LEFT"),
        ShapeCatalogItem("PAREN_RIGHT", "Paren )", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "PAREN_RIGHT"),
        ShapeCatalogItem("HORIZONTAL_LINE", "Horiz", ShapeCategory.LINES, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("VERTICAL_LINE", "Vert", ShapeCategory.LINES, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("DIAGONAL_UP", "Diag Up", ShapeCategory.LINES, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("DIAGONAL_DOWN", "Diag Dn", ShapeCategory.LINES, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("DASHED_ARROW", "Dash Arr", ShapeCategory.LINES, ShapeType.ARROW, "ARROW"),
        ShapeCatalogItem("DOTTED_ARROW", "Dot Arr", ShapeCategory.LINES, ShapeType.ARROW, "ARROW"),
        ShapeCatalogItem("DASHED_DOUBLE_ARROW", "Dash 2x", ShapeCategory.LINES, ShapeType.DOUBLE_ARROW, "DOUBLE_ARROW"),
        ShapeCatalogItem("THICK_ARROW", "Thick Arr", ShapeCategory.LINES, ShapeType.ARROW, "BLOCK_ARROW_RIGHT"),
        ShapeCatalogItem("THIN_ARROW", "Thin Arr", ShapeCategory.LINES, ShapeType.ARROW, "ARROW"),
        ShapeCatalogItem("L_CONNECTOR", "L-Link", ShapeCategory.LINES, ShapeType.LINE, "ELBOW_CONNECTOR"),
        ShapeCatalogItem("Z_CONNECTOR", "Z-Link", ShapeCategory.LINES, ShapeType.LINE, "ELBOW_CONNECTOR"),
        ShapeCatalogItem("S_CONNECTOR", "S-Curve", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "WAVE_LINE"),
        ShapeCatalogItem("DIMENSION_LINE", "Measure", ShapeCategory.LINES, ShapeType.DOUBLE_ARROW, "DOUBLE_ARROW"),
        ShapeCatalogItem("LEADER_LINE", "Leader", ShapeCategory.LINES, ShapeType.ARROW, "STEP_ARROW"),
        ShapeCatalogItem("PARALLEL_LINES", "Parallel", ShapeCategory.LINES, ShapeType.LINE, "PARALLEL_LINES"),
        ShapeCatalogItem("PERPENDICULAR_LINES", "Perp ⊥", ShapeCategory.LINES, ShapeType.LINE, "PERPENDICULAR_LINES"),
        ShapeCatalogItem("CROSSHAIR_LINES", "Crosshair", ShapeCategory.LINES, ShapeType.LINE, "PLUS_SIGN"),
        ShapeCatalogItem("TANGENT_LINE", "Tangent", ShapeCategory.LINES, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("CHORD_LINE", "Chord", ShapeCategory.LINES, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("SECANT_LINE", "Secant", ShapeCategory.LINES, ShapeType.ARROW, "ARROW"),
        ShapeCatalogItem("ARC_90", "Arc 90°", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "QUARTER_CIRCLE"),
        ShapeCatalogItem("ARC_180", "Arc 180°", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "SEMICIRCLE"),
        ShapeCatalogItem("SPIRAL", "Spiral", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "SPIRAL"),
        ShapeCatalogItem("CALLOUT_LINE", "Callout", ShapeCategory.LINES, ShapeType.ARROW, "STEP_ARROW"),
        ShapeCatalogItem("FLOW_CONNECTOR", "Flow Link", ShapeCategory.LINES, ShapeType.ARROW, "ARROW"),
        ShapeCatalogItem("REVERSE_CURVE", "Rev Curve", ShapeCategory.LINES, ShapeType.CURVED_ARROW, "RETURN_ARROW")
    )

    val threeDShapes: List<ShapeCatalogItem> = listOf(
        ShapeCatalogItem("CUBE_3D", "Cube", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("CUBOID_3D", "Cuboid", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("CYLINDER_3D", "Cylinder", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("CONE_3D", "Cone", ShapeCategory.THREE_D, ShapeType.CONE, "CONE_3D"),
        ShapeCatalogItem("SPHERE_3D", "Sphere", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("PYRAMID_3D", "Pyramid", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("HEMISPHERE_3D", "Hemi", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("TRI_PRISM_3D", "Tri Prism", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("HEX_PRISM_3D", "Hex Prism", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("PENT_PRISM_3D", "Pent Prism", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("TETRAHEDRON_3D", "Tetra", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("OCTAHEDRON_3D", "Octa", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("FRUSTUM_CONE_3D", "Frustum", ShapeCategory.THREE_D, ShapeType.CONE, "CONE_3D"),
        ShapeCatalogItem("FRUSTUM_PYR_3D", "Trunc Pyr", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("CAPSULE_3D", "Capsule", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("DOME_3D", "Dome", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("ELLIPSOID_3D", "Ellipsoid", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("TORUS_3D", "Torus", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("HOLLOW_CYL_3D", "Pipe", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("HALF_CYL_3D", "Half Cyl", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("HORIZ_CYL_3D", "Drum", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("INV_CONE_3D", "Funnel", ShapeCategory.THREE_D, ShapeType.CONE, "CONE_3D"),
        ShapeCatalogItem("DOUBLE_CONE_3D", "Hourglass", ShapeCategory.THREE_D, ShapeType.CONE, "CONE_3D"),
        ShapeCatalogItem("WEDGE_3D", "Wedge", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("STAIRS_3D", "Stairs", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("L_BLOCK_3D", "L-Block", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("T_BLOCK_3D", "T-Block", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("ARCH_3D", "Arch", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("PILLAR_3D", "Pillar", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("SLAB_3D", "Slab", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("WALL_3D", "Wall", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("FRAME_3D", "Frame", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("OPEN_BOX_3D", "Open Box", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("TENT_3D", "Tent", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("HOUSE_3D", "House", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("CRYSTAL_3D", "Crystal", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("DIAMOND_3D", "Gem 3D", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("RING_3D", "Ring", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("DISC_3D", "Disc", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("STACK_CUBE_3D", "Stack", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBE_3D"),
        ShapeCatalogItem("DATABASE_3D", "Database", ShapeCategory.THREE_D, ShapeType.CYLINDER, "FLOW_DATABASE"),
        ShapeCatalogItem("SERVER_3D", "Server", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("BARREL_3D", "Barrel", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("SILO_3D", "Silo", ShapeCategory.THREE_D, ShapeType.CYLINDER, "CYLINDER_3D"),
        ShapeCatalogItem("BEAM_3D", "Beam", ShapeCategory.THREE_D, ShapeType.CUBE, "CUBOID_3D"),
        ShapeCatalogItem("STEP_PYR_3D", "Step Pyr", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("BIPYRAMID_3D", "Bipyr", ShapeCategory.THREE_D, ShapeType.PYRAMID, "PYRAMID_3D"),
        ShapeCatalogItem("DODECA_3D", "Dodeca", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("ICOSA_3D", "Icosa", ShapeCategory.THREE_D, ShapeType.SPHERE, "SPHERE_3D"),
        ShapeCatalogItem("STAR_3D", "Star 3D", ShapeCategory.THREE_D, ShapeType.PYRAMID, "STAR")
    )

    val mathShapes: List<ShapeCatalogItem> = listOf(
        ShapeCatalogItem("AXES_2D", "2D Axes", ShapeCategory.MATH, ShapeType.COORDINATE_AXES, "AXES_2D"),
        ShapeCatalogItem("QUADRANTS_4", "4-Quad", ShapeCategory.MATH, ShapeType.COORDINATE_AXES, "AXES_2D"),
        ShapeCatalogItem("NUMBER_LINE", "Num Line", ShapeCategory.MATH, ShapeType.NUMBER_LINE, "NUMBER_LINE"),
        ShapeCatalogItem("INTEGER_LINE", "Int Line", ShapeCategory.MATH, ShapeType.NUMBER_LINE, "NUMBER_LINE"),
        ShapeCatalogItem("TABLE_2X2", "Table 2x2", ShapeCategory.MATH, ShapeType.TABLE),
        ShapeCatalogItem("TABLE_3X3", "Table 3x3", ShapeCategory.MATH, ShapeType.TABLE),
        ShapeCatalogItem("VENN_2", "Venn 2", ShapeCategory.MATH, ShapeType.CIRCLE, "VENN_2"),
        ShapeCatalogItem("VENN_3", "Venn 3", ShapeCategory.MATH, ShapeType.CIRCLE, "VENN_3"),
        ShapeCatalogItem("ANGLE_ARC", "Angle", ShapeCategory.MATH, ShapeType.LINE, "ANGLE_ARC"),
        ShapeCatalogItem("RIGHT_ANGLE_MARK", "90° Angle", ShapeCategory.MATH, ShapeType.LINE, "RIGHT_ANGLE_MARK"),
        ShapeCatalogItem("ACUTE_ANGLE", "Acute ∠", ShapeCategory.MATH, ShapeType.LINE, "ANGLE_ARC"),
        ShapeCatalogItem("OBTUSE_ANGLE", "Obtuse ∠", ShapeCategory.MATH, ShapeType.LINE, "ANGLE_ARC"),
        ShapeCatalogItem("STRAIGHT_ANGLE", "180° ∠", ShapeCategory.MATH, ShapeType.LINE, "NUMBER_LINE"),
        ShapeCatalogItem("PROTRACTOR", "Protractor", ShapeCategory.MATH, ShapeType.CIRCLE, "SEMICIRCLE"),
        ShapeCatalogItem("PARALLEL_MATH", "Parallel ∥", ShapeCategory.MATH, ShapeType.LINE, "PARALLEL_LINES"),
        ShapeCatalogItem("PERP_MATH", "Perp ⊥", ShapeCategory.MATH, ShapeType.LINE, "PERPENDICULAR_LINES"),
        ShapeCatalogItem("SINE_WAVE", "Sin(x)", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "WAVE_LINE"),
        ShapeCatalogItem("COSINE_WAVE", "Cos(x)", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "WAVE_LINE"),
        ShapeCatalogItem("PARABOLA_UP", "x² Up", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "CURVED_ARROW"),
        ShapeCatalogItem("PARABOLA_DOWN", "-x² Down", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "CURVED_ARROW"),
        ShapeCatalogItem("EXP_CURVE", "eˣ Curve", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "CURVED_ARROW"),
        ShapeCatalogItem("LOG_CURVE", "Log(x)", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "CURVED_ARROW"),
        ShapeCatalogItem("ABS_V_GRAPH", "|x| Graph", ShapeCategory.MATH, ShapeType.LINE, "ZIGZAG_LINE"),
        ShapeCatalogItem("STEP_FUNC", "Step f(x)", ShapeCategory.MATH, ShapeType.LINE, "ELBOW_CONNECTOR"),
        ShapeCatalogItem("BAR_CHART", "Bar Chart", ShapeCategory.MATH, ShapeType.TABLE, "AXES_2D"),
        ShapeCatalogItem("HISTOGRAM", "Histogram", ShapeCategory.MATH, ShapeType.TABLE, "AXES_2D"),
        ShapeCatalogItem("PIE_CHART", "Pie Chart", ShapeCategory.MATH, ShapeType.CIRCLE, "QUARTER_CIRCLE"),
        ShapeCatalogItem("LINE_GRAPH", "Line Graph", ShapeCategory.MATH, ShapeType.COORDINATE_AXES, "ZIGZAG_LINE"),
        ShapeCatalogItem("SCATTER_PLOT", "Scatter", ShapeCategory.MATH, ShapeType.COORDINATE_AXES, "AXES_2D"),
        ShapeCatalogItem("BOX_PLOT", "Box Plot", ShapeCategory.MATH, ShapeType.RECTANGLE, "FLOW_SUBROUTINE"),
        ShapeCatalogItem("INTEGRAL_SIGN", "Integral ∫", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "INTEGRAL_SIGN"),
        ShapeCatalogItem("SIGMA_SUM", "Sigma ∑", ShapeCategory.MATH, ShapeType.LINE, "SIGMA_SUM"),
        ShapeCatalogItem("INFINITY_LOOP", "Infinity ∞", ShapeCategory.MATH, ShapeType.CIRCLE, "INFINITY_LOOP"),
        ShapeCatalogItem("SPIRAL_MATH", "Spiral", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "SPIRAL"),
        ShapeCatalogItem("PLUS_MATH", "Plus +", ShapeCategory.MATH, ShapeType.LINE, "PLUS_SIGN"),
        ShapeCatalogItem("CROSS_MATH", "Multiply ×", ShapeCategory.MATH, ShapeType.LINE, "CROSS_MARK"),
        ShapeCatalogItem("GRID_3X3", "Grid 3x3", ShapeCategory.MATH, ShapeType.TABLE),
        ShapeCatalogItem("GRID_4X4", "Grid 4x4", ShapeCategory.MATH, ShapeType.TABLE),
        ShapeCatalogItem("MATRIX_2X2", "Matrix [2]", ShapeCategory.MATH, ShapeType.RECTANGLE, "SQUARE_BRACKET_LEFT"),
        ShapeCatalogItem("MATRIX_3X3", "Matrix [3]", ShapeCategory.MATH, ShapeType.RECTANGLE, "SQUARE_BRACKET_RIGHT"),
        ShapeCatalogItem("SET_BRACES", "Set { }", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "CURLY_BRACE_LEFT"),
        ShapeCatalogItem("INTERVAL_OPEN", "Open ( )", ShapeCategory.MATH, ShapeType.CURVED_ARROW, "PAREN_LEFT"),
        ShapeCatalogItem("INTERVAL_CLOSED", "Closed [ ]", ShapeCategory.MATH, ShapeType.RECTANGLE, "SQUARE_BRACKET_LEFT"),
        ShapeCatalogItem("FRACTION_BAR", "Fraction", ShapeCategory.MATH, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("RAY_MATH", "Ray →", ShapeCategory.MATH, ShapeType.ARROW, "RAY"),
        ShapeCatalogItem("SEGMENT_MATH", "Segment", ShapeCategory.MATH, ShapeType.LINE, "LINE"),
        ShapeCatalogItem("VECTOR_MATH", "Vector", ShapeCategory.MATH, ShapeType.ARROW, "ARROW"),
        ShapeCatalogItem("TRI_EQ_MATH", "Equilateral", ShapeCategory.MATH, ShapeType.TRIANGLE),
        ShapeCatalogItem("TRI_RIGHT_MATH", "Pythagoras", ShapeCategory.MATH, ShapeType.RIGHT_TRIANGLE),
        ShapeCatalogItem("CIRCLE_RADIUS", "Radius r", ShapeCategory.MATH, ShapeType.CIRCLE, "CIRCLE")
    )

    val allShapes: List<ShapeCatalogItem> by lazy {
        twoDShapes + lineShapes + threeDShapes + mathShapes
    }

    private val defaultFrequentIds = listOf(
        "RECTANGLE", "CIRCLE", "TRIANGLE", "ARROW",
        "LINE", "SQUARE", "CUBE_3D", "AXES_2D",
        "STAR", "DIAMOND", "CYLINDER_3D", "NUMBER_LINE"
    )

    fun getShapesForCategory(context: Context, category: ShapeCategory): List<ShapeCatalogItem> =
        when (category) {
            ShapeCategory.FREQUENT -> getFrequentlyUsed(context)
            ShapeCategory.TWO_D -> twoDShapes
            ShapeCategory.LINES -> lineShapes
            ShapeCategory.THREE_D -> threeDShapes
            ShapeCategory.MATH -> mathShapes
        }

    fun recordShapeUsed(context: Context, shapeId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_USAGE_COUNTS, "{}") ?: "{}"
        val json = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
        json.put(shapeId, json.optInt(shapeId, 0) + 1)
        prefs.edit().putString(KEY_USAGE_COUNTS, json.toString()).apply()
    }

    fun getFrequentlyUsed(context: Context): List<ShapeCatalogItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_USAGE_COUNTS, "{}") ?: "{}"
        val json = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
        val byId = allShapes.associateBy { it.id }

        val usedSorted = json.keys().asSequence()
            .mapNotNull { id -> byId[id]?.let { it to json.optInt(id, 0) } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .toMutableList()

        // Fill up with essential defaults so the Frequently Used tab is immediately helpful
        val existingIds = usedSorted.map { it.id }.toMutableSet()
        for (defId in defaultFrequentIds) {
            if (usedSorted.size >= 24) break
            if (existingIds.add(defId)) {
                byId[defId]?.let { usedSorted.add(it) }
            }
        }
        return usedSorted
    }
}
