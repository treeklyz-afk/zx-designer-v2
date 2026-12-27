package com.zxdesigner.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Container binding a list of visual ZxLogicBlock items to an activity event.
 * eventName examples: "onCreate", "onResume", "onClick:<widgetId>", "onSwitch:<widgetId>"
 */
public class ZxEventLogic implements Serializable {
    public String eventName = "onCreate";
    public String displayName = "onCreate (Screen Start)";
    public List<ZxLogicBlock> blocks = new ArrayList<>();

    public ZxEventLogic() {}

    public ZxEventLogic(String eventName, String displayName) {
        this.eventName = eventName;
        this.displayName = displayName;
    }
}
