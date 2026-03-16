package io.allincode.tazapay;

public class IncomingEvent {


    private int id;
    private String name;


    public IncomingEvent(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return "IncomingEvent{" +
                "id=" + id +
                ", name='" + name + '\'' +
                '}';
    }
}
