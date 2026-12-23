package com.aquatriage.module1_reporting;

import android.location.Location;
import android.net.Uri;

import androidx.lifecycle.ViewModel;

public class ReportFlowViewModel extends ViewModel {
    private Uri photoUri;
    private Uri videoUri;
    private Location location;
    private AiDetectionResult result;
    private String locationId = "";
    private String faculty = "";
    private String building = "";
    private String room = "";
    private String category = "";
    private String flowClass = "";
    private String department = "";
    private String description = "";

    public Uri getPhotoUri() { return photoUri; }
    public void setPhotoUri(Uri value) { photoUri = value; }
    public Uri getVideoUri() { return videoUri; }
    public void setVideoUri(Uri value) { videoUri = value; }
    public Location getLocation() { return location; }
    public void setLocation(Location value) { location = value; }
    public AiDetectionResult getResult() { return result; }
    public void setResult(AiDetectionResult value) { result = value; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String value) { locationId = value == null ? "" : value; }
    public String getFaculty() { return faculty; }
    public void setFaculty(String value) { faculty = value; }
    public String getBuilding() { return building; }
    public void setBuilding(String value) { building = value; }
    public String getRoom() { return room; }
    public void setRoom(String value) { room = value; }
    public String getCategory() { return category; }
    public void setCategory(String value) { category = value; }
    public String getFlowClass() { return flowClass; }
    public void setFlowClass(String value) { flowClass = value; }
    public String getDepartment() { return department; }
    public void setDepartment(String value) { department = value; }
    public String getDescription() { return description; }
    public void setDescription(String value) { description = value; }

    public void clear() {
        photoUri = null; videoUri = null; location = null; result = null;
        locationId = ""; faculty = ""; building = ""; room = ""; category = ""; flowClass = "";
        department = ""; description = "";
    }
}
