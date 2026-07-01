package protocolo;

public class Packet {

    //Declaração das variáveis do cabeçalho do pacote:
    private PacketType tipo;
    private int numeroSequencia;
    private int numeroAck;
    private short tamanhoDados;
    private byte[] dados;

    public Packet(PacketType tipo ,int numeroSequencia,int numeroAck,short tamanhoDados,byte[] dados){
        this.tipo = tipo;
        this.numeroSequencia = numeroSequencia;
        this.numeroAck = numeroAck;
        this.tamanhoDados = tamanhoDados;
        this.dados = dados;
       }

    public int getNumeroAck() {
        return numeroAck;
    }

    public int getNumeroSequencia() {
        return numeroSequencia;
    }

    public PacketType getTipo() {
        return tipo;
    }

    public short getTamanhoDados() {
        return tamanhoDados;
    }

    public byte[] getDados() {
        return dados;
    }

    @Override
    public String toString() {
        return "Packet{" +
                "tipo=" + tipo +
                ", numSeq=" + numeroSequencia +
                ", numAck=" + numeroAck +
                ", tamanhoDados=" + (dados != null ? dados.length : 0) +
                '}';
    }

}