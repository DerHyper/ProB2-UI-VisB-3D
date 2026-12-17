package de.prob2.ui.dataimport.nativecadimport.FreeCad;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import de.prob2.ui.dataimport.nativecadimport.CadJoint;
import de.prob2.ui.dataimport.nativecadimport.ConstrainedParameter;
import de.prob2.ui.dataimport.nativecadimport.ConstrainedParameter.BType;
import de.prob2.ui.dataimport.nativecadimport.AbstractMachineJointData;

public class FreeCadHandler extends DefaultHandler {
    // Elements
    private static final String OBJECT_DATA = "ObjectData";
    private static final String OBJECT = "Object";
    private static final String PROPERTY = "Property";
    private static final String FLOAT = "Float";
    private static final String BOOL = "Bool";
    private static final String INTEGER = "Integer";
    private static final String ENUM = "Enum";
    private static final String PROPERTYPLACEMENT = "PropertyPlacement";
    private static final String XLINK = "XLink";
    private static final String XLINKSUB = "XLinkSub";

    // Attributes
    private static final String NAME = "name";
    private static final String OBJ = "obj";
    private static final String VALUE = "value";

    // FCStd Joint variables (raw XML property names)
    private static final String ANGLE = "Angle";
    private static final String ANGLEMAX = "AngleMax";
    private static final String ANGLEMIN = "AngleMin";
    private static final String DISTANCE = "Distance";
    private static final String DISTANCE2 = "Distance2";
    private static final String LENGTHMIN = "LengthMin";
    private static final String LENGTHMAX = "LengthMax";
    private static final String ENABLEANGLEMAX = "EnableAngleMax";
    private static final String ENABLEANGLEMIN = "EnableAngleMin";
    private static final String ENABLELENGTHMAX = "EnableLengthMax";
    private static final String ENABLELENGTHMIN = "EnableLengthMin";

    // Properties needed to compute the current joint angle
    private static final String JOINTTYPE = "JointType";
    private static final String REFERENCE1 = "Reference1";
    private static final String REFERENCE2 = "Reference2";
    private static final String PLACEMENT = "Placement";
    private static final String PLACEMENT1 = "Placement1";
    private static final String PLACEMENT2 = "Placement2";
    private static final String OFFSET1 = "Offset1";
    private static final String OFFSET2 = "Offset2";
    private static final String TYPE_REVOLUTE = "Revolute";

    // Base names of the resulting ConstrainedParameter instances
    private static final String PARAM_ANGLE = "Angle";
    private static final String PARAM_DISTANCE = "Distance";
    private static final String PARAM_DISTANCE2 = "Distance2";

    // Local variables
    private AbstractMachineJointData parseData = new AbstractMachineJointData();
    private CadJoint currentJoint;
    private String currentObjectName;
    private String currentProperty;
    private boolean inObjectData;
    private Map<String, ConstrainedParameter> parametersInProgress;

    // Data collected for the post-processing step in endDocument()
    private final Map<String, CadJoint> jointsByObject = new LinkedHashMap<>();
    private final Map<String, Map<String, ConstrainedParameter>> parametersByObject = new HashMap<>();
    private final Map<String, Map<String, FreeCadPlacement>> placements = new HashMap<>();
    private final Map<String, Map<String, String>> references = new HashMap<>();
    private final Map<String, String> jointTypes = new HashMap<>();
    private int jointTypeIndex = -1;
    private List<String> jointTypeNames = new ArrayList<>();

    @Override
    public void startDocument() throws SAXException {
        parseData = new AbstractMachineJointData();
    }

    @Override
    public void startElement(String uri, String lName, String qName, Attributes attr) throws SAXException {
        switch (qName) {
            case OBJECT_DATA -> inObjectData = true;
            case OBJECT -> handleStartObject(attr);
            case PROPERTY -> handleStartProperty(attr);
            case FLOAT -> handleFloat(attr);
            case BOOL -> handleBool(attr);
            case INTEGER -> handleInteger(attr);
            case ENUM -> handleEnum(attr);
            case PROPERTYPLACEMENT -> handlePlacement(attr);
            case XLINK, XLINKSUB -> handleLink(attr);
            default -> {}
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) throws SAXException {
        switch (qName) {
            case OBJECT -> handleEndObject();
            case PROPERTY -> handleEndProperty();
            case OBJECT_DATA -> inObjectData = false;
            default -> {}
        }
    }

    /** Runs after the whole file has been read, so referenced parts are known regardless of their order. */
    @Override
    public void endDocument() throws SAXException {
        for (Map.Entry<String, CadJoint> entry : jointsByObject.entrySet()) {
            String objectName = entry.getKey();
            CadJoint joint = entry.getValue();
            String type = jointTypes.get(objectName);
            joint.setType(type);
            if (!TYPE_REVOLUTE.equals(type)) {
                continue;
            }
            Double angle = computeRevoluteAngle(objectName);
            if (angle == null) {
                continue;
            }
            ConstrainedParameter angleParam = parametersByObject.get(objectName).get(PARAM_ANGLE);
            if (angleParam == null) {
                angleParam = new ConstrainedParameter(PARAM_ANGLE, BType.FLOAT);
                joint.addParameter(angleParam);
            }
            angleParam.setCurrentValue((float) normalize(angle, angleParam));
        }
    }

    private void handleStartObject(Attributes attr) {
        if (!inObjectData) {
            return; // <Objects> section only lists type/name; the data is in <ObjectData>
        }
        currentJoint = new CadJoint();
        currentObjectName = attr.getValue(NAME);
        currentJoint.setName(currentObjectName);
        parametersInProgress = new HashMap<>();
    }

    private void handleStartProperty(Attributes attr) {
        currentProperty = attr.getValue(NAME);
        if (JOINTTYPE.equals(currentProperty)) {
            jointTypeIndex = -1;
            jointTypeNames = new ArrayList<>();
        }
    }

    private void handleEndProperty() {
        if (JOINTTYPE.equals(currentProperty) && currentObjectName != null
                && jointTypeIndex >= 0 && jointTypeIndex < jointTypeNames.size()) {
            jointTypes.put(currentObjectName, jointTypeNames.get(jointTypeIndex));
        }
        currentProperty = null;
    }

    private void handleInteger(Attributes attr) {
        if (JOINTTYPE.equals(currentProperty)) {
            jointTypeIndex = Integer.parseInt(attr.getValue(VALUE));
        }
    }

    private void handleEnum(Attributes attr) {
        if (JOINTTYPE.equals(currentProperty)) {
            jointTypeNames.add(attr.getValue(VALUE));
        }
    }

    private void handlePlacement(Attributes attr) {
        if (!inObjectData || currentObjectName == null || currentProperty == null) {
            return;
        }
        placements.computeIfAbsent(currentObjectName, k -> new HashMap<>())
                .put(currentProperty, FreeCadPlacement.fromAttributes(attr));
    }

    private void handleLink(Attributes attr) {
        if (!inObjectData || currentObjectName == null) {
            return;
        }
        if (!REFERENCE1.equals(currentProperty) && !REFERENCE2.equals(currentProperty)) {
            return;
        }
        String target = attr.getValue(NAME) != null ? attr.getValue(NAME) : attr.getValue(OBJ);
        if (target != null && !target.isEmpty()) {
            references.computeIfAbsent(currentObjectName, k -> new HashMap<>())
                    .putIfAbsent(currentProperty, target); // keep the first object of the list
        }
    }

    private void handleFloat(Attributes attr) {
        if (currentProperty == null) {
            return;
        }
        Float value = Float.valueOf(attr.getValue(VALUE));
        switch (currentProperty) {
            case ANGLE       -> getOrCreate(PARAM_ANGLE, BType.FLOAT).setCurrentValue(value);
            case ANGLEMIN    -> getOrCreate(PARAM_ANGLE, BType.FLOAT).setMin(value);
            case ANGLEMAX    -> getOrCreate(PARAM_ANGLE, BType.FLOAT).setMax(value);
            case DISTANCE    -> getOrCreate(PARAM_DISTANCE, BType.FLOAT).setCurrentValue(value);
            case LENGTHMIN   -> getOrCreate(PARAM_DISTANCE, BType.FLOAT).setMin(value);
            case LENGTHMAX   -> getOrCreate(PARAM_DISTANCE, BType.FLOAT).setMax(value);
            case DISTANCE2   -> getOrCreate(PARAM_DISTANCE2, BType.FLOAT).setCurrentValue(value);
            default -> {}
        }
    }

    private void handleBool(Attributes attr) {
        if (currentProperty == null) {
            return;
        }
        Boolean value = Boolean.valueOf(attr.getValue(VALUE));
        switch (currentProperty) {
            case ENABLEANGLEMIN  -> getOrCreate(PARAM_ANGLE, BType.FLOAT).setEnableMin(value);
            case ENABLEANGLEMAX  -> getOrCreate(PARAM_ANGLE, BType.FLOAT).setEnableMax(value);
            case ENABLELENGTHMIN -> getOrCreate(PARAM_DISTANCE, BType.FLOAT).setEnableMin(value);
            case ENABLELENGTHMAX -> getOrCreate(PARAM_DISTANCE, BType.FLOAT).setEnableMax(value);
            default -> {}
        }
    }

    private ConstrainedParameter getOrCreate(String paramName, BType type) {
        ConstrainedParameter parameter = parametersInProgress.get(paramName);
        if (parameter == null) {
            parameter = new ConstrainedParameter(paramName, type);
            parametersInProgress.put(paramName, parameter);
        }
        return parameter;
    }

    private void handleEndObject() {
        if (!inObjectData || currentJoint == null) {
            return;
        }
        for (ConstrainedParameter parameter : parametersInProgress.values()) {
            currentJoint.addParameter(parameter);
        }
        parseData.addCadJoint(currentJoint);
        jointsByObject.put(currentObjectName, currentJoint);
        parametersByObject.put(currentObjectName, parametersInProgress);
        currentJoint = null;
        currentObjectName = null;
    }

    // ---- Angle computation -------------------------------------------------

    private FreeCadPlacement placementOf(String object, String property) {
        Map<String, FreeCadPlacement> map = placements.get(object);
        FreeCadPlacement p = map == null ? null : map.get(property);
        return p == null ? FreeCadPlacement.IDENTITY : p;
    }

    /**
     * Current rotation of a revolute joint about its Z axis in degrees, derived from the
     * placements of the two connected parts. Returns null if a reference is missing.
     */
    private Double computeRevoluteAngle(String joint) {
        Map<String, String> refs = references.get(joint);
        if (refs == null || !refs.containsKey(REFERENCE1) || !refs.containsKey(REFERENCE2)) {
            return null;
        }
        String part1 = refs.get(REFERENCE1);
        String part2 = refs.get(REFERENCE2);

        FreeCadPlacement jcs1 = placementOf(part1, PLACEMENT)
                .multiply(placementOf(joint, PLACEMENT1)).multiply(placementOf(joint, OFFSET1));
        FreeCadPlacement jcs2 = placementOf(part2, PLACEMENT)
                .multiply(placementOf(joint, PLACEMENT2)).multiply(placementOf(joint, OFFSET2));
        return jcs1.inverse().multiply(jcs2).zRotationDegrees();
    }

    /** Shifts by 360 deg into the limit window (if any) and rounds away numerical noise. */
    private double normalize(double angle, ConstrainedParameter p) {
        if (Boolean.TRUE.equals(p.getEnableMin()) && p.getMin() != null) {
            double min = ((Float) p.getMin()).doubleValue();
            while (angle < min - 1e-4) angle += 360;
            while (angle >= min + 360) angle -= 360;
        }
        return Math.round(angle * 1e4) / 1e4;
    }

    public AbstractMachineJointData getParseData() {
        return parseData;
    }
}