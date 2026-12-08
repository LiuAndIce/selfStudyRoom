package cn.sias.study.entity;

public final class Models {
    public record Account(String login, String secret, String role) {}
    public record Identity(String login, String role) implements java.io.Serializable {}
    public record Room(String id, String label) {}
    public record Seat(String code, String room, String state) {}
    public record Booking(long id, String seat, String room, String login, long created, long deadline,
                          long finish, Long checked, Long closed, String state) {}
}
