import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Writes an all-air structure file (NBT) for the game tests, which build their machines with setBlock.
 * Usage: java tools/EmptyStructure.java <out.nbt> <size>
 */
public class EmptyStructure {
    static final byte END = 0, INT = 3, STRING = 8, LIST = 9, COMPOUND = 10;

    public static void main(String[] args) throws Exception {
        int size = Integer.parseInt(args[1]);
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(args[0])))) {
            out.writeByte(COMPOUND);
            out.writeUTF("");

            out.writeByte(INT);
            out.writeUTF("DataVersion");
            out.writeInt(3955); // 1.21.1

            out.writeByte(LIST);
            out.writeUTF("size");
            out.writeByte(INT);
            out.writeInt(3);
            for (int i = 0; i < 3; i++)
                out.writeInt(size);

            out.writeByte(LIST);
            out.writeUTF("palette");
            out.writeByte(COMPOUND);
            out.writeInt(1);
            out.writeByte(STRING);
            out.writeUTF("Name");
            out.writeUTF("minecraft:air");
            out.writeByte(END);

            out.writeByte(LIST);
            out.writeUTF("blocks");
            out.writeByte(COMPOUND);
            out.writeInt(0);

            out.writeByte(LIST);
            out.writeUTF("entities");
            out.writeByte(COMPOUND);
            out.writeInt(0);

            out.writeByte(END);
        }
    }
}
