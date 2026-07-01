package emissor;

import protocolo.*;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Emissor {

    // Tempo (ms) que o pacote mais antigo não confirmado pode ficar sem ACK
    // antes de retransmitirmos toda a janela (timeout do Go-Back-N)
    private static final int TIMEOUT_GBN_MS = 1000;

    // Tempo (ms) que cada chamada de socket.receive() espera por um pacote
    // antes de devolver o controle pro loop (pra podermos checar o timeout)
    private static final int TIMEOUT_RECEIVE_MS = 100;

    // Faz o handshake inicial com o Receptor: envia probPerda, pathDestino e
    // tamanhoArquivo, e espera a confirmação (ACK com numeroAck == -1).
    // Retorna true se confirmado, false se esgotar as tentativas.
    private static boolean realizarHandshake(DatagramSocket socket, InetAddress ipReceptor, double probPerda, String pathDestino, long tamanhoArquivo) throws IOException {

        // Monta as 3 informações do handshake numa única string, separadas por ';'
        String info = probPerda + ";" + pathDestino + ";" + tamanhoArquivo;

        byte[] dadosHandshake = info.getBytes();

        // numeroSequencia e numeroAck não se aplicam ao handshake, por isso -1
        Packet handshake = new Packet(PacketType.HANDSHAKE, -1, -1, (short) dadosHandshake.length, dadosHandshake);

        byte[] bytesHandshake = PacketSerializer.serialize(handshake);

        // Tempo máximo de espera por uma resposta antes de tentar de novo
        socket.setSoTimeout(2000);

        int tentativas = 0;

        // Buffer para receber a resposta do Receptor
        byte[] bufferResposta = new byte[1024];

        while (tentativas < 10) {

            DatagramPacket envio = new DatagramPacket(bytesHandshake, bytesHandshake.length, ipReceptor, 5000);

            socket.send(envio);

            System.out.println("Handshake enviado (tentativa " + (tentativas + 1) + ")");

            try {

                DatagramPacket respostaUDP = new DatagramPacket(bufferResposta, bufferResposta.length);

                socket.receive(respostaUDP);

                // Corta só os bytes realmente recebidos, descartando o restante do buffer (lixo/zeros)
                byte[] dadosValidos = Arrays.copyOf(respostaUDP.getData(), respostaUDP.getLength()
                );

                Packet resposta = PacketSerializer.deserialize(dadosValidos);

                // Confirma que é especificamente o ACK do handshake (numeroAck == -1 é o "código" combinado)
                if (resposta.getTipo() == PacketType.ACK
                        && resposta.getNumeroAck() == -1) {

                    System.out.println("Handshake confirmado!");

                    return true;
                }

            } catch (SocketTimeoutException e) {

                // Não chegou resposta a tempo: conta como mais uma tentativa e o while manda de novo
                tentativas++;

                System.out.println(
                        "Sem resposta. Tentando novamente..."
                );
            }
        }

        System.out.println("Receptor não respondeu.");

        return false;
    }

    // Lê o arquivo inteiro do disco e monta a lista completa de pacotes DATA,
    // já numerados sequencialmente (0, 1, 2, ...).
    // Isso é feito uma única vez, antes de começar a enviar qualquer coisa pela rede,
    // pois é o que permite "voltar" e reenviar pacotes antigos no Go-Back-N
    // sem precisar reler o arquivo do disco.
    private static List<Packet> criarPacotes(File arquivo) throws IOException {

        List<Packet> pacotes = new ArrayList<>();

        try (FileInputStream fis = new FileInputStream(arquivo)) {

            // Buffer de leitura do arquivo (payload máximo por pacote)
            byte[] bufferLeituraArquivo = new byte[1024];

            int numeroSequencia = 0;

            int bytesLidos;

            while ((bytesLidos = fis.read(bufferLeituraArquivo)) != -1) {

                // Copia só os bytes realmente lidos (a última leitura pode ser menor que 1024)
                byte[] dadosSegmento = Arrays.copyOf(bufferLeituraArquivo, bytesLidos);

                Packet pacoteDados = new Packet(PacketType.DATA, numeroSequencia, 0, (short) bytesLidos, dadosSegmento);

                pacotes.add(pacoteDados);

                numeroSequencia++;
            }
        }

        System.out.println("Total de pacotes criados: " + pacotes.size());

        return pacotes;
    }


    // Envia um único pacote da lista pela rede (sem esperar resposta —
    // só o "send" puro). Usado tanto pro envio normal quanto pra retransmissão.
    private static void enviarPacote(DatagramSocket socket, InetAddress ipReceptor, Packet pacote) throws IOException {

        byte[] bytesPacote = PacketSerializer.serialize(pacote);

        DatagramPacket pacoteUDP = new DatagramPacket(bytesPacote, bytesPacote.length, ipReceptor, 5000);

        socket.send(pacoteUDP);
    }


    // Implementação da janela deslizante do Go-Back-N.
    //
    // base       -> número de sequência do pacote mais antigo ainda não confirmado
    // nextSeqNum -> próximo número de sequência a ser enviado
    //
    // Enquanto nextSeqNum - base < tamanhoJanela, ainda há espaço pra mandar
    // mais pacotes sem esperar ACK. Só existe UM timer, sempre referente
    // ao pacote "base": se ele expirar, retransmitimos TODOS os pacotes
    // de base até nextSeqNum - 1 (não só o pacote perdido).
    private static void enviarArquivo(DatagramSocket socket, InetAddress ipReceptor, List<Packet> pacotes, int tamanhoJanela) throws IOException {


        int totalPacotes = pacotes.size();

        int base = 0;
        int nextSeqNum = 0;

        // Timestamp de quando o timer do pacote "base" começou a contar.
        // -1 significa "nenhum timer ativo" (não há pacote pendente de confirmação)
        long inicioTemporizador = -1;

        // Esse timeout curto é só pra socket.receive() não bloquear pra sempre,
        // permitindo voltar ao loop e checar se o timer do GBN expirou
        socket.setSoTimeout(TIMEOUT_RECEIVE_MS);

        byte[] bufferAck = new byte[1024];

        while (base < totalPacotes) {

            // ---------- 1) Envia todos os pacotes que cabem na janela ----------
            while (nextSeqNum < base + tamanhoJanela && nextSeqNum < totalPacotes) {

                enviarPacote(socket, ipReceptor, pacotes.get(nextSeqNum));

                System.out.println("Pacote " + nextSeqNum + " enviado. (janela: base=" + base + ")");

                // Só liga o timer quando o primeiro pacote da janela é enviado;
                // os demais pacotes da mesma janela usam esse mesmo timer (não criam um novo)
                if (inicioTemporizador == -1) {
                    inicioTemporizador = System.currentTimeMillis();
                }

                nextSeqNum++;
            }

            // ---------- 2) Tenta receber um ACK, sem bloquear por muito tempo ----------
            try {

                DatagramPacket pacoteAckUDP = new DatagramPacket(bufferAck, bufferAck.length);

                socket.receive(pacoteAckUDP);

                byte[] dadosValidos = Arrays.copyOf(pacoteAckUDP.getData(), pacoteAckUDP.getLength());

                Packet pacoteAck = PacketSerializer.deserialize(dadosValidos);

                if (pacoteAck.getTipo() == PacketType.ACK && pacoteAck.getNumeroAck() >= base) {

                    // ACK cumulativo: confirma esse pacote e todos os anteriores ainda pendentes
                    base = pacoteAck.getNumeroAck() + 1;

                    System.out.println("ACK recebido: " + pacoteAck.getNumeroAck() + " | nova base=" + base);

                    if (base == nextSeqNum) {
                        // Não há mais nenhum pacote pendente -> desliga o timer
                        inicioTemporizador = -1;
                    } else {
                        // Ainda há pacotes pendentes -> reinicia o timer pro novo pacote "base"
                        inicioTemporizador = System.currentTimeMillis();
                    }
                }

            } catch (SocketTimeoutException e) {
                // Não chegou nenhum ACK dentro desse intervalo curto — segue o loop normalmente,
                // a checagem do timeout do GBN (passo 3) é quem decide se precisa retransmitir
            }

            // ---------- 3) Verifica se o timer do pacote "base" expirou ----------
            if (inicioTemporizador != -1 && (System.currentTimeMillis() - inicioTemporizador) >= TIMEOUT_GBN_MS) {

                System.out.println("TIMEOUT! Retransmitindo pacotes de " + base + " até " + (nextSeqNum - 1));

                for (int seq = base; seq < nextSeqNum; seq++) {
                    enviarPacote(socket, ipReceptor, pacotes.get(seq));
                }

                // Reinicia o timer a partir de agora, referente ao pacote "base"
                inicioTemporizador = System.currentTimeMillis();
            }
        }

        // ---------- Todos os pacotes já foram confirmados (base == totalPacotes) ----------
        // Avisa o Receptor que a transmissão terminou, mandando um pacote de controle FIN.
        // numeroSequencia e numeroAck não se aplicam aqui, por isso -1 (mesmo padrão do handshake)
        Packet fin = new Packet(PacketType.FIN, -1, -1, (short) 0, new byte[0]);

        enviarPacote(socket, ipReceptor, fin);

        System.out.println("Pacote FIN enviado.");

        System.out.println("Arquivo enviado.");
    }

    // Extrai o IP a partir de "IP:pathDestino" (tudo antes do primeiro ':')
    private static InetAddress obterIpDestino(String destinoCompleto) throws UnknownHostException {

        int idx = destinoCompleto.indexOf(':');

        String ipStr = destinoCompleto.substring(0, idx);

        return InetAddress.getByName(ipStr);
    }

    // Extrai o caminho de destino a partir de "IP:pathDestino" (tudo depois do primeiro ':')
    private static String obterPathDestino(String destinoCompleto) {

        int idx = destinoCompleto.indexOf(':');

        return destinoCompleto.substring(idx + 1);
    }

    public static void main(String[] args) throws IOException {

        String arquivoOrigem = args[0];
        String destinoCompleto = args[1];

        int tamanhoJanela = Integer.parseInt(args[2]);

        double probPerda = Double.parseDouble(args[3]);

        InetAddress ipReceptor = obterIpDestino(destinoCompleto);

        String pathDestino = obterPathDestino(destinoCompleto);

        File arquivo = new File(arquivoOrigem);

        if (!arquivo.exists()) {
            System.out.println("Arquivo não encontrado: " + arquivo.getAbsolutePath());
            return;
        }

        long tamanhoArquivo = arquivo.length();

        DatagramSocket socket = new DatagramSocket();

        boolean conectado = realizarHandshake(socket, ipReceptor, probPerda, pathDestino, tamanhoArquivo);

        if (!conectado) {
            socket.close();
            return;
        }

        long inicioTransferencia = System.currentTimeMillis();

        // Monta todos os pacotes em memória antes de começar a enviar
        List<Packet> pacotes = criarPacotes(arquivo);

        enviarArquivo(socket, ipReceptor, pacotes, tamanhoJanela);

        long fimTransferencia = System.currentTimeMillis();                       // <- NOVO (2)
        double duracaoSegundos = (fimTransferencia - inicioTransferencia) / 1000.0;
        double throughputKBs = (tamanhoArquivo / 1024.0) / duracaoSegundos;

        System.out.println("\n=== Estatísticas da transferência ===");
        System.out.println("Tempo total: " + String.format("%.2f", duracaoSegundos) + " s");
        System.out.println("Throughput: " + String.format("%.2f", throughputKBs) + " KB/s");

        socket.close();
    }
}