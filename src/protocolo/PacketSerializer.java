package protocolo;

import java.nio.ByteBuffer;

public class PacketSerializer {

    public static byte[] serialize(Packet packet) {

        ByteBuffer buffer = ByteBuffer.allocate(11 + packet.getTamanhoDados());
        buffer.put((byte) packet.getTipo().ordinal());
        buffer.putInt(packet.getNumeroSequencia());
        buffer.putInt(packet.getNumeroAck());
        buffer.putShort(packet.getTamanhoDados());
        buffer.put(packet.getDados());

        return buffer.array();
    }

    public static Packet deserialize(byte[] bytes) {


        ByteBuffer buffer = ByteBuffer.wrap(bytes);

        byte tipo = buffer.get();
        PacketType tipoPacote = PacketType.values()[tipo];

        int numeroSequencia = buffer.getInt();
        int numeroAck = buffer.getInt();
        short tamanhoDados = buffer.getShort();

        byte[] dados = new byte[tamanhoDados];
        buffer.get(dados);

        return new Packet
                (tipoPacote,
                        numeroSequencia,
                        numeroAck,
                        tamanhoDados,
                        dados);
    }
}