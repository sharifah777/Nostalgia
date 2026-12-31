package com.example.nostalgia;

public class Reminder {

    private String id;
    private String title;
    private String message;
    private String time;
    private String date;
    private String repeatType;
    private String selectedDays;
    private boolean enabled;

    public Reminder() {
        // Required empty constructor for Firebase
    }

    public Reminder(
            String id,
            String title,
            String message,
            String time,
            String date,
            String repeatType,
            String selectedDays,
            boolean enabled
    ) {
        this.id = id;
        this.title = title;
        this.message = message;
        this.time = time;
        this.date = date;
        this.repeatType = repeatType;
        this.selectedDays = selectedDays;
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getRepeatType() {
        return repeatType;
    }

    public void setRepeatType(String repeatType) {
        this.repeatType = repeatType;
    }

    public String getSelectedDays() {
        return selectedDays;
    }

    public void setSelectedDays(String selectedDays) {
        this.selectedDays = selectedDays;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
