public enum StatusCode {

    BAD_GATEWAY(502, "Bad-Gateway");

    public final int code;
    public final String name;

    StatusCode(int code, String name) {
        this.code = code;
        this.name = name;
    }

}
