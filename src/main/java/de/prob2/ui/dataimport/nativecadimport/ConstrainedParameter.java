package de.prob2.ui.dataimport.nativecadimport;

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
        this.name = name;
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public BType getType() {
        return type;
    }

    public Object getCurrentValue() {
        return getValueOrInit(currentValue);
    }

    public void setCurrentValue(Object currentValue, String doc) {
        this.currentValue = currentValue;
        this.currentDoc = doc;
    }

    public Object getMin() {
        return getValueOrInit(min);
    }

    public void setMin(Object min, String doc) {
        this.min = min;
        this.minDoc = doc;
    }

    public Object getMax() {
        return getValueOrInit(max);
    }

    public void setMax(Object max, String doc) {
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
    
    public String getMaxDoc() {
        return maxDoc;
    }
    
    public String getEnableMinDoc() {
        return enableMinDoc;
    }
       
    public String getEnableMaxDoc() {
        return enableMaxDoc;
    }

    @Override
    public String toString() {
        return ReflectionToStringBuilder.toString(this);
    }

    private Object getValueOrInit(Object object)
    {
        if (object == null) {
            switch (type) {
                case BType.BOOL:
                    object = false;
                    break;
                case BType.FLOAT:
                    object = 0f;
                    break;
                case BType.INTEGER:
                    object = 0;
                    break;
                default:
                    object = 0;
                    break;
            }
        }
        return object;
    }
}