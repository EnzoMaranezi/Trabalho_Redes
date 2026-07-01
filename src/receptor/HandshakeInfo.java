package receptor;

import java.net.InetAddress;

public class HandshakeInfo {

    private final double probPerda;
    private final String pathDestino;
    private final long tamanhoArquivo;
    private final InetAddress ipEmissor;
    private final int portaEmissor;

    public HandshakeInfo(double probPerda,
                         String pathDestino,
                         long tamanhoArquivo,
                         InetAddress ipEmissor,
                         int portaEmissor) {

        this.probPerda = probPerda;
        this.pathDestino = pathDestino;
        this.tamanhoArquivo = tamanhoArquivo;
        this.ipEmissor = ipEmissor;
        this.portaEmissor = portaEmissor;
    }

    public double getProbPerda() {
        return probPerda;
    }

    public String getPathDestino() {
        return pathDestino;
    }

    public long getTamanhoArquivo() {
        return tamanhoArquivo;
    }

    public InetAddress getIpEmissor() {
        return ipEmissor;
    }

    public int getPortaEmissor() {
        return portaEmissor;
    }
}