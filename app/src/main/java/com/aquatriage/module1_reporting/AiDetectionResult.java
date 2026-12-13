package com.aquatriage.module1_reporting;

import com.google.gson.annotations.SerializedName;

public class AiDetectionResult {
    @SerializedName("locationId") public String locationId;
    @SerializedName("faculty") public String faculty;
    @SerializedName("building") public String building;
    @SerializedName("room") public String room;
    @SerializedName("category") public String category;
    @SerializedName("flowClass") public String flowClass;
    @SerializedName("estimatedLitresPerDay") public double estimatedLitresPerDay;
    @SerializedName("receivingDepartment") public String receivingDepartment;
    @SerializedName("description") public String description;
    @SerializedName("leaking") public boolean leaking;

    public void applyOperationalFaultDefault() {
        if (!leaking) estimatedLitresPerDay = 0;
    }
}
