package me.felix.javamitm.model;

public enum StatusCode {

    BAD_GATEWAY(502, "Bad-Gateway");

    public final int CODE;
    public final String NAME;

    StatusCode(int CODE, String NAME) {
        this.CODE = CODE;
        this.NAME = NAME;
    }

}
