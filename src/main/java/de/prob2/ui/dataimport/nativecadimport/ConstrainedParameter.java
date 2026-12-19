package de.prob2.ui.dataimport.nativecadimport;

import java.util.Optional;

import org.apache.commons.lang3.builder.ReflectionToStringBuilder;

public class ConstrainedParameter {
    private final String name; // e.g. "Angle", "Distance"
    private final BType type; // FLOAT, BOOL, INTEGER
    private Object currentValue;
    private String currentDoc;
    private Object min;
    private String minDoc;
    private Object max;
    private String maxDoc;
    private boolean enableMin;
    private String enableMinDoc;
    private boolean enableMax;
    private String enableMaxDoc;

    public enum BType {
        INTEGER, FLOAT, BOOL
    }

    public ConstrainedParameter(String name, BType type) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Parameter name must not be empty");
        }
        if (type == null) {
            throw new IllegalArgumentException("Parameter '" + name + "' needs a type");
        }
        this.name = name;
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public BType getType() {
        return type;
    }

    /** Empty if the CAD format does not provide a start value. */
    public Optional<Object> getCurrentValue() {
        return Optional.ofNullable(currentValue);
    }

    public void setCurrentValue(Object currentValue, String doc) {
        validateType(currentValue);
        this.currentValue = currentValue;
        this.currentDoc = doc;
    }

    public Optional<Object> getMin() {
        return Optional.ofNullable(min);
    }

    public void setMin(Object min, String doc) {
        validateType(min);
        this.min = min;
        this.minDoc = doc;
    }

    public Optional<Object> getMax() {
        return Optional.ofNullable(max);
    }

    public void setMax(Object max, String doc) {
        validateType(min);
        this.max = max;
        this.maxDoc = doc;
    }

    public Boolean getEnableMin() {
        return enableMin;
    }

    public void setEnableMin(Boolean enableMin, String doc) {
        this.enableMin = enableMin;
        this.enableMinDoc = doc;
    }

    public Boolean getEnableMax() {
        return enableMax;
    }

    public void setEnableMax(Boolean enableMax, String doc) {
        this.enableMax = enableMax;
        this.enableMaxDoc = doc;
    }

    public String getCurrentDoc() {
        return currentDoc;
    }
    
    public String getMinDoc() {
        return minDoc;
    }

    /** True if a lower limit is enabled and has a value. */
    public boolean hasActiveMin() {
        return Boolean.TRUE.equals(enableMin) && min != null;
    }
    
    public String getMaxDoc() {
        return maxDoc;
    }

    /** True if an upper limit is enabled and has a value. */
    public boolean hasActiveMax() {
        return Boolean.TRUE.equals(enableMax) && max != null;
    }
    public String getEnableMinDoc() {
        return enableMinDoc;
    }
       
    public String getEnableMaxDoc() {
        return enableMaxDoc;
    }

    /**
     * Returns a neutral value (0 / false) that respects the active limits.
     * The value is clamped into [min, max], so that the generated invariant
     * is not violated directly after the initialisation.
     */
    public Object getDefaultValueWithinLimits() {
        return switch (type) {
            case BOOL -> Boolean.FALSE;
            case INTEGER -> {
                int v = 0;
                if (hasActiveMin()) {
                    v = Math.max(v, ((Number) min).intValue());
                }
                if (hasActiveMax()) {
                    v = Math.min(v, ((Number) max).intValue());
                }
                yield v;
            }
            case FLOAT -> {
                double v = 0.0;
                if (hasActiveMin()) {
                    v = Math.max(v, ((Number) min).doubleValue());
                }
                if (hasActiveMax()) {
                    v = Math.min(v, ((Number) max).doubleValue());
                }
                yield v;
            }
        };
    }

    @Override
    public String toString() {
        return ReflectionToStringBuilder.toString(this);
    }


    private void validateType(Object value) {
        if (value == null) {
            return;
        }
        boolean doesMatchType = switch (type) {
            case FLOAT -> value instanceof Float || value instanceof Double;
            case INTEGER -> value instanceof Integer;
            case BOOL -> value instanceof Boolean;
        };
        if (!doesMatchType) {
            throw new IllegalArgumentException("Parameter '" + name + "' expects " + type
                    + " but got " + value.getClass().getSimpleName());
        }
    }
}