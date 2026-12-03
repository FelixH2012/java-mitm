package me.felix.javamitm;

import java.nio.charset.StandardCharsets;

public class ByteUtil {

    /**
     * Returns the given input String as an UTF8 Byte array
     * @param input the input
     * @return the String as an UTF8 Byte array
     */
    public static byte[] toByte(final String input) {
        return input.getBytes(StandardCharsets.UTF_8);
    }

}
