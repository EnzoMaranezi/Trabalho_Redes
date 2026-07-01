package receptor;

import protocolo.Packet;
import protocolo.PacketSerializer;
import protocolo.PacketType;

import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.Arrays;
import java.util.Random;

public class Receptor {

    private static HandshakeInfo realizarHandshake(DatagramSocket server) throws IOException {

        System.out.println("Aguardando handshake...");

        byte[] bufferHandshake = new byte[2048];

        while (true) {

            DatagramPacket udp = new DatagramPacket(bufferHandshake, bufferHandshake.length);
            server.receive(udp);

            byte[] dadosValidos = Arrays.copyOf(udp.getData(), udp.getLength());
            Packet packet = PacketSerializer.deserialize(dadosValidos);

            if (packet.getTipo() != PacketType.HANDSHAKE) {
                continue;
            }

            String[] partes = new String(packet.getDados()).split(";");

            double probPerda = Double.parseDouble(partes[0]);
            String pathDestino = partes[1];
            long tamanhoArquivo = Long.parseLong(partes[2]);

            System.out.println("Handshake recebido.");
            System.out.println("Probabilidade de perda: " + probPerda);
            System.out.println("Destino: " + pathDestino);
            System.out.println("Tamanho do arquivo: " + tamanhoArquivo);

            Packet ack = new Packet(PacketType.ACK, -1, -1, (short) 0, new byte[0]);
            byte[] bytesAck = PacketSerializer.serialize(ack);

            DatagramPacket resposta =
                    new DatagramPacket(bytesAck, bytesAck.length, udp.getAddress(), udp.getPort());

            server.send(resposta);

            System.out.println("ACK do handshake enviado.");

            return new HandshakeInfo(probPerda, pathDestino, tamanhoArquivo,
                    udp.getAddress(), udp.getPort());
        }
    }

    private static void receberArquivo(DatagramSocket server, HandshakeInfo info) throws IOException {

        byte[] bufferDados = new byte[2048];
        Random gerador = new Random();

        int expectedSeqNum = 0;

        // guarda só o último ACK válido (sequência)
        int ultimoAck = -1;

        int totalRecebidos = 0;
        int totalPerdaSimulada = 0;
        int totalForaDeOrdem = 0;

        try (FileOutputStream fos = new FileOutputStream(info.getPathDestino())) {

            boolean recebendo = true;

            while (recebendo) {

                DatagramPacket udp = new DatagramPacket(bufferDados, bufferDados.length);
                server.receive(udp);

                byte[] dadosValidos = Arrays.copyOf(udp.getData(), udp.getLength());
                Packet pacoteDados = PacketSerializer.deserialize(dadosValidos);

                // FIN
                if (pacoteDados.getTipo() == PacketType.FIN) {
                    System.out.println("Pacote FIN recebido. Encerrando recepção.");
                    break;
                }

                // só DATA entra na lógica
                if (pacoteDados.getTipo() != PacketType.DATA) {
                    continue;
                }

                int seq = pacoteDados.getNumeroSequencia();

                // ---------- FORA DE ORDEM ----------
                if (seq != expectedSeqNum) {

                    totalForaDeOrdem++;

                    System.out.println("Pacote " + seq +
                            " fora de ordem (esperado=" + expectedSeqNum + ").");

                    // reenviar último ACK válido
                    if (ultimoAck >= 0) {
                        Packet ack = new Packet(PacketType.ACK, -1, ultimoAck, (short) 0, new byte[0]);
                        byte[] bytesAck = PacketSerializer.serialize(ack);

                        DatagramPacket resposta =
                                new DatagramPacket(bytesAck, bytesAck.length, udp.getAddress(), udp.getPort());

                        server.send(resposta);
                    }

                    continue;
                }

                // ---------- SIMULA PERDA ----------
                double r = gerador.nextDouble();

                if (r < info.getProbPerda()) {

                    totalPerdaSimulada++;

                    System.out.println("Pacote " + seq +
                            " perdido (simulado, r=" + String.format("%.3f", r) + ").");

                    continue;
                }

                // ---------- ACEITO ----------
                fos.write(pacoteDados.getDados());
                totalRecebidos++;

                Packet ack = new Packet(PacketType.ACK, -1, expectedSeqNum, (short) 0, new byte[0]);

                byte[] bytesAck = PacketSerializer.serialize(ack);

                DatagramPacket resposta =
                        new DatagramPacket(bytesAck, bytesAck.length, udp.getAddress(), udp.getPort());

                server.send(resposta);

                ultimoAck = expectedSeqNum;

                if (expectedSeqNum % 100 == 0) {
                    System.out.println("Pacote " + expectedSeqNum + " recebido.");
                    System.out.println("ACK " + expectedSeqNum + " enviado.");
                }

                expectedSeqNum++;
            }
        }

        System.out.println("\n=== Transferência concluída ===");
        System.out.println("Pacotes recebidos e gravados : " + totalRecebidos);
        System.out.println("Pacotes perdidos (simulados)  : " + totalPerdaSimulada);
        System.out.println("Pacotes fora de ordem          : " + totalForaDeOrdem);
        System.out.println("Arquivo recebido com sucesso.");
    }

    public static void main(String[] args) throws IOException {

        DatagramSocket server = new DatagramSocket(5000);

        HandshakeInfo info = realizarHandshake(server);

        receberArquivo(server, info);

        server.close();
    }
}