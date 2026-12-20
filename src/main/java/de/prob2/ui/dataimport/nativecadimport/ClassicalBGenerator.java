package de.prob2.ui.dataimport.nativecadimport;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import de.prob2.ui.dataimport.CADDataImportDialog.ImportSettings;
import de.prob2.ui.dataimport.nativecadimport.ConstrainedParameter.BType;
import de.prob2.ui.internal.StageManager;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;

@Singleton
public class ClassicalBGenerator {
    /**
     * Represents one entry on the BMachineContent
     */
    protected class MachineContentEntry
    {
        public String contentEntry;
        public String documentation;
        public MachineContentEntry(String contentEntry, String documentation) {
            this.contentEntry = contentEntry;
            this.documentation = documentation;
        }
    }
    /**
     * Intermediate representation of a b machine that contains all
     * the parsed data in a format that is easier to then print into
     * the final b machine.
     */
    protected class BMachineContent {
        public String machineName = "Machine";
        public List<MachineContentEntry> concreteConstants = new ArrayList<>();
        public List<MachineContentEntry> abstractVariables = new ArrayList<>();
        public List<MachineContentEntry> properties = new ArrayList<>();
        public List<MachineContentEntry> invariants = new ArrayList<>();
        public List<MachineContentEntry> assertions = new ArrayList<>();
        public List<String> initialisations = new ArrayList<>();
        public List<BMachineOperation> operations = new ArrayList<>();

        public class BMachineOperation {
            public String head;
            public String documentation;
            public List<String> guards = new ArrayList<>();
            public List<String> effect = new ArrayList<>();
        }
    }

    private static final String SUFFIX_INITIAL = "_INITIAL";
    private static final String SUFFIX_MIN = "_MIN";
    private static final String SUFFIX_MAX = "_MAX";
    private static final String SUFFIX_CURRENT = "_current";

    private static final String OPERATIONS_VAR_NAME = "value";

    private static final String INDENT = "  ";
    private static final String SECTION_MACHINE = "MACHINE";
    private static final String SECTION_CONCRETE_CONSTANTS = "CONCRETE_CONSTANTS";
    private static final String SECTION_ABSTRACT_VARIABLES = "ABSTRACT_VARIABLES";
    private static final String SECTION_PROPERTIES = "PROPERTIES";
    private static final String SECTION_INVARIANT = "INVARIANT";
    private static final String SECTION_ASSERTIONS = "ASSERTIONS";
    private static final String SECTION_INITIALISATION = "INITIALISATION";
    private static final String SECTION_OPERATIONS = "OPERATIONS";

    private static final String DESC_START = "/*@desc ";
    private static final String DESC_END = " */";

    private static final String NO_DOC_FOUND = "No documentation was found.";
    private static final String NO_VALUE_FOUND = "No value found. Replaced with a neutral value (0 / false) that respects the active limits.";

    private StageManager stageManager;
    private ImportSettings settings;

    private String currentConstantNameInitial;
    private String currentConstantNameMin;
    private String currentConstantNameMax;
    private String currentVariableName;
    private boolean printMin;
    private boolean printMax;
    private boolean ignoreWarnings;
    
    @Inject
    public ClassicalBGenerator(StageManager stageManager) {
        this.stageManager = stageManager;
    }

    /**
     * Parses the internal cad data into a classical B machine file string.
     */
    public String parseIntoBMachine(AbstractMachineJointData joints, ImportSettings settings) throws IOException
    {
        ignoreWarnings = false;
        this.settings = settings;
        BMachineContent content = ParseDataToBMachineContent(joints);
        String machine = BMachineContentToMachineString(content);
        return machine;
    }

    /**
     * Transforms the ParseData into a BMachineContent object, that
     * represents the final machine much better.
     * @param joints
     * @return
     */
    private BMachineContent ParseDataToBMachineContent(AbstractMachineJointData joints)
    {
        BMachineContent content = new BMachineContent();
        content.machineName = joints.getMachineName();

        for (CadJoint joint : joints.getCadJoints()) {
            for (ConstrainedParameter parameter : joint.getParameters()) {
                constructContent(content, joint, parameter);
            }
        }

        return content;
    }

    /**
     * Populates the BMachineContent with content that describes the individual lines inside of each 
     * machine section, without any formatting.
     * @param content
     * @param joint
     * @param parameter
     */
    private void constructContent(
            BMachineContent content,
            CadJoint joint,
            ConstrainedParameter parameter) {
        String parameterPrefix = joint.getName() + "_" + parameter.getName();
        currentConstantNameInitial = parameterPrefix.toUpperCase() + SUFFIX_INITIAL;
        currentConstantNameMin = parameterPrefix.toUpperCase() + SUFFIX_MIN;
        currentConstantNameMax = parameterPrefix.toUpperCase() + SUFFIX_MAX;
        currentVariableName = parameterPrefix + SUFFIX_CURRENT;
        printMin = settings.doAlwaysIncludeMinMax || Boolean.TRUE.equals(parameter.getEnableMin());
        printMax = settings.doAlwaysIncludeMinMax || Boolean.TRUE.equals(parameter.getEnableMax());
        
        constructConstants(content, parameter);
        constructVariables(content, parameter);
        constructProperties(content, joint, parameter);
        constructInvariants(content, parameter);
        constructAssertions(content);
        constructInitialisation(content);
        constructOperations(content);
    }

/** 
 * Populates the machines constants.
*/
private void constructConstants(BMachineContent content, ConstrainedParameter parameter) {
    String initialDoc = buildDoc("", parameter.getCurrentValue().isEmpty(), parameter.getCurrentDoc());
    content.concreteConstants.add(new MachineContentEntry(currentConstantNameInitial, initialDoc));

    // EnableMin and enableMax vars are not included in the final machine, because 
    // they do not describe a changeable value that controls how a joint moves, 
    // but a static configuration values that never changes.
    // TODO: Check if there is any case where these constants are needed.
    if (printMin) {
        String minDoc = buildDoc("Minimum: ", parameter.getMin().isEmpty(), parameter.getMinDoc());
        content.concreteConstants.add(new MachineContentEntry(currentConstantNameMin, minDoc));
    }

    if (printMax) {
        String maxDoc = buildDoc("Maximum: ", parameter.getMax().isEmpty(), parameter.getMaxDoc());
        content.concreteConstants.add(new MachineContentEntry(currentConstantNameMax, maxDoc));
    }
}

/**
 * Populates the machines variables.
 * @param content
 */
private void constructVariables(BMachineContent content, ConstrainedParameter parameter) {
    String doc = buildDoc("", false, parameter.getCurrentDoc());
    content.abstractVariables.add(new MachineContentEntry(currentVariableName, doc));
}

/**
 * Builds a doc string: prefix, note if the value was missing, and doc of the
 * CAD format (or a fallback if there is none).
 */
private String buildDoc(String prefix, boolean valueMissing, String doc) {
    StringBuilder sb = new StringBuilder();
    sb.append(prefix);
    if (valueMissing) {
        sb.append(NO_VALUE_FOUND);
        sb.append(" ");
    }
    if (doc == null) {
        sb.append(NO_DOC_FOUND);
    } else {
        sb.append(doc);
    }
    return sb.toString();
}
    
    /**
     * Populates the machines properties with a constants type and value
     */
    private void constructProperties(BMachineContent content, CadJoint joint, ConstrainedParameter parameter) {
        constructTypeProperty(content, parameter, currentConstantNameInitial);
        if (parameter.getCurrentValue().isEmpty()) {
            sendMissingValueAlert(currentConstantNameInitial, joint, parameter);
            constructValueProperty(content, parameter, currentConstantNameInitial, parameter.getDefaultValueWithinLimits());
        } else {
            constructValueProperty(content, parameter, currentConstantNameInitial, parameter.getCurrentValue().get());
        }

        if (printMin) {
            constructTypeProperty(content, parameter, currentConstantNameMin);
            if (parameter.getMin().isEmpty()) {
                sendMissingValueAlert(currentConstantNameMin, joint, parameter);
                constructValueProperty(content, parameter, currentConstantNameMin, parameter.getDefaultValueWithinLimits());
            } else {
                constructValueProperty(content, parameter, currentConstantNameMin, parameter.getMin().get());
            }
        }

        if (printMax) {
            constructTypeProperty(content, parameter, currentConstantNameMax);
            if (parameter.getMax().isEmpty()) {
                sendMissingValueAlert(currentConstantNameMax, joint, parameter);
                constructValueProperty(content, parameter, currentConstantNameMax, parameter.getDefaultValueWithinLimits());
            } else {
                constructValueProperty(content, parameter, currentConstantNameMax, parameter.getMax().get());
            }
        }
    }

    private void sendMissingValueAlert(String missingValueName, CadJoint joint, ConstrainedParameter parameter) {
        if (ignoreWarnings) {
            return;
        }
        if (Platform.isFxApplicationThread()) {
            showMissingValueAlert(missingValueName, joint, parameter);
            return;
        }
    
        // Called from a background thread: show the alert on the FX thread and wait for the answer
        FutureTask<Void> task = new FutureTask<>(() -> {
            showMissingValueAlert(missingValueName, joint, parameter);
            return null;
        });
        Platform.runLater(task);
        try {
            task.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Could not show the missing value warning", e.getCause());
        }
    }
    
    private void showMissingValueAlert(String missingValueName, CadJoint joint, ConstrainedParameter parameter) {
        Alert alert = stageManager.makeAlertWithCheckBox(
                AlertType.WARNING,
                List.of(ButtonType.OK),
                "dataimport.nativecad.missingValue.header",
                "dataimport.nativecad.missingValue.ignoreFurther",
                "dataimport.nativecad.missingValue.content",
                missingValueName, parameter.getName(), joint.getName());
        alert.showAndWait();
        ignoreWarnings = alert.getDialogPane().getProperties().get("checkBox") instanceof CheckBox cb && cb.isSelected();
    }

    private void constructTypeProperty(BMachineContent content, ConstrainedParameter parameter, String constantName) {
        StringBuilder sb = new StringBuilder();
        sb.append(constantName);
        sb.append(" : ");
        sb.append(bTypeName(parameter.getType()));
        String doc = parameter.getName() + " is of type " + bTypeName(parameter.getType());
        MachineContentEntry entry = new MachineContentEntry(sb.toString(), doc);
        content.properties.add(entry);
    }

    private String bTypeName(BType type) {
        return switch (type) {
            case FLOAT -> "FLOAT";
            case BOOL -> "BOOL";
            case INTEGER -> "INTEGER";
        };
    }

    private void constructValueProperty(BMachineContent content, ConstrainedParameter parameter, String constantName,
            Object currentValue) {
        StringBuilder sb = new StringBuilder();
        sb.append(constantName);
        sb.append(" = ");
        switch (parameter.getType()) {
            case FLOAT -> sb.append(new BigDecimal(currentValue.toString()).toPlainString());
            case BOOL -> sb.append(Boolean.toString((Boolean) currentValue));
            case INTEGER -> sb.append(Integer.toString((Integer) currentValue));
            default -> sb.append("UNKNOWN_TYPE"); // This should never happen
        }
        String doc = "Initial value of " + constantName;
        MachineContentEntry entry = new MachineContentEntry(sb.toString(), doc);
        content.properties.add(entry);
    }
    
    private void constructAssertions(BMachineContent content) {
        // Currently no Assertions are created
    }
    
    private void constructInvariants(BMachineContent content, ConstrainedParameter parameter) {
        StringBuilder typeSB = new StringBuilder();
        typeSB.append(currentVariableName);
        typeSB.append(" : ");
        typeSB.append(bTypeName(parameter.getType()));
        String doc = parameter.getName() + " is of type " + bTypeName(parameter.getType());
        MachineContentEntry entry = new MachineContentEntry(typeSB.toString(), doc);
        content.invariants.add(entry);
        
        if (printMin) {
            StringBuilder sb = new StringBuilder();
            sb.append(currentVariableName);
            sb.append(" >= ");
            sb.append(currentConstantNameMin);
            String docMin = parameter.getName() + " has to be greater than or equal to " + currentConstantNameMin;
            content.invariants.add(new MachineContentEntry(sb.toString(), docMin));
        }

        if (printMax) {
            StringBuilder sb = new StringBuilder();
            sb.append(currentVariableName);
            sb.append(" <= ");
            sb.append(currentConstantNameMax);
            String docMax = parameter.getName() + " has to be smaller than or equal to " + currentConstantNameMax;
            content.invariants.add(new MachineContentEntry(sb.toString(), docMax));
        }
    }

    private void constructInitialisation(BMachineContent content) {
        StringBuilder sb = new StringBuilder();
        sb.append(currentVariableName);
        sb.append(" := ");
        sb.append(currentConstantNameInitial);
        content.initialisations.add(sb.toString());
    }
    
    private void constructOperations(BMachineContent content) {
        BMachineContent.BMachineOperation operation = content.new BMachineOperation();

        // Head
        StringBuilder headBuilder = new StringBuilder();
        headBuilder.append("set_");
        headBuilder.append(currentVariableName);
        headBuilder.append("(");
        headBuilder.append(OPERATIONS_VAR_NAME);
        headBuilder.append(")");
        operation.head = headBuilder.toString();

        // Guards
        List<String> guards = new ArrayList<>();
        if (printMin) {
            StringBuilder selectRulesBuilder = new StringBuilder();
            selectRulesBuilder.append(OPERATIONS_VAR_NAME);
            selectRulesBuilder.append(" >= ");
            selectRulesBuilder.append(currentConstantNameMin);
            guards.add(selectRulesBuilder.toString());
        }
        if (printMax) {
            StringBuilder selectRulesBuilder = new StringBuilder();
            selectRulesBuilder.append(OPERATIONS_VAR_NAME);
            selectRulesBuilder.append(" <= ");
            selectRulesBuilder.append(currentConstantNameMax);
            guards.add(selectRulesBuilder.toString());
        }
        operation.guards = guards;

        // Effects
        StringBuilder effectBuilder = new StringBuilder();
        effectBuilder.append(currentVariableName);
        effectBuilder.append(" := ");
        effectBuilder.append(OPERATIONS_VAR_NAME);
        operation.effect.add(effectBuilder.toString());

        operation.documentation = "Change the value of " + currentVariableName + " to ${" + OPERATIONS_VAR_NAME + "}";

        content.operations.add(operation);
    }

    /**
     * Generates a String that represents a classical B machine file.
     * @param content The content used to generate the machine file
     * @return
     */
    private String BMachineContentToMachineString(BMachineContent content) {
        StringBuilder machineBuilder = new StringBuilder();

        appendMachine(content, machineBuilder);
        appendSection(machineBuilder, SECTION_CONCRETE_CONSTANTS, content.concreteConstants, ",");
        appendSection(machineBuilder, SECTION_ABSTRACT_VARIABLES, content.abstractVariables, ",");
        appendSection(machineBuilder, SECTION_PROPERTIES, content.properties, " &");
        appendSection(machineBuilder, SECTION_INVARIANT, content.invariants, " &");
        appendSection(machineBuilder, SECTION_ASSERTIONS, content.assertions, ";");
        appendInitialisation(machineBuilder, SECTION_INITIALISATION, content.initialisations, " ||");
        appendOperations(machineBuilder, content.operations);
        machineBuilder.append("END\n");

        return machineBuilder.toString();
    }

    private void appendMachine(BMachineContent content, StringBuilder machineBuilder) {
        machineBuilder.append(SECTION_MACHINE);
        machineBuilder.append(" ");
        machineBuilder.append(content.machineName);
        machineBuilder.append("\n");
    }

    /**
     * Appends a section header followed by its entries. Empty sections are skipped,
     * because an empty clause is a syntax error in classical B.
     */
    private void appendSection(StringBuilder sb, String sectionName, List<MachineContentEntry> entries,
            String separator) {
        if (entries.isEmpty()) {
            return;
        }
        sb.append(sectionName).append("\n");
        appendLinesWithDoc(sb, entries, separator, INDENT);
    }
    
    /**
     * Appends a section header followed by its entries. Empty sections are skipped,
     * because an empty clause is a syntax error in classical B.
     */
    private void appendInitialisation(StringBuilder sb, String sectionName, List<String> entries, String separator) {
        if (entries.isEmpty()) {
            return;
        }
        sb.append(sectionName).append("\n");
        appendLines(sb, entries, separator, INDENT);
    }

    /**
     * Appends all entries together with thier doc explanation one per line, 
     * joined by the given separator at the end of each line (except the last one).
     */
    private void appendLinesWithDoc(StringBuilder sb, List<MachineContentEntry> entries, String separator, String indent) {
        for (int i = 0; i < entries.size(); i++) {
            sb.append(indent);
            MachineContentEntry entry = entries.get(i);
            sb.append(entry.contentEntry);
            sb.append(DESC_START);
            sb.append(entry.documentation);
            sb.append(DESC_END);
            if (i < entries.size() - 1) {
                sb.append(separator);
            }
            sb.append("\n");
        }
    }

    /**
     * Appends all entries one per line, joined by the given separator at the end of each
     * line (except the last one).
     */
    private void appendLines(StringBuilder sb, List<String> entries, String separator, String indent) {
        for (int i = 0; i < entries.size(); i++) {
            sb.append(indent).append(entries.get(i));
            if (i < entries.size() - 1) {
                sb.append(separator);
            }
            sb.append("\n");
        }
    }

    private void appendOperations(StringBuilder sb, List<BMachineContent.BMachineOperation> operations) {
        if (operations.isEmpty()) {
            return;
        }
        sb.append(SECTION_OPERATIONS).append("\n");
        for (int i = 0; i < operations.size(); i++) {
            appendOperation(sb, operations.get(i));
            if (i < operations.size() - 1) {
                sb.append(DESC_START);
                sb.append(operations.get(i).documentation);
                sb.append(DESC_END);
                sb.append(";");
            }
            sb.append("\n");
        }
    }

    private void appendOperation(StringBuilder sb, BMachineContent.BMachineOperation operation) {
        String bodyIndent = INDENT + INDENT;

        sb.append(INDENT);
        sb.append(operation.head);
        sb.append(" = \n");
        if (operation.guards.isEmpty()) {
            sb.append(INDENT).append("BEGIN\n");
        } else {
            sb.append(INDENT).append("SELECT\n");
            appendLines(sb, operation.guards, " &", bodyIndent);
            sb.append(INDENT).append("THEN\n");
        }
        appendLines(sb, operation.effect, " ||", bodyIndent);
        sb.append(INDENT).append("END");
    }
}
