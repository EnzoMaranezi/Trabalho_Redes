README — Trabalho Final de Redes de Computadores (UNIFAL-MG)

## Pré-requisitos
- JDK 11 ou superior instalado, com `java` e `javac` disponíveis no PATH
- Verifique com: `java -version` e `javac -version`

## Visão Geral:

Este projeto implementa um protocolo confiável de transferência de arquivos sobre UDP utilizando a técnica Go-Back-N (GBN), conforme descrito em Kurose & Ross.

Como o UDP não garante confiabilidade, o sistema adiciona controle de fluxo, numeração de pacotes, ACK cumulativo e retransmissão em caso de timeout.

Além disso, o receptor simula perdas de pacotes de forma probabilística para validar o comportamento do protocolo em ambiente local (LAN).

# Funcionalidades Implementadas:

✔ Transferência de arquivos binários via UDP

✔ Implementação do protocolo Go-Back-N (GBN)


✔ Janela deslizante no emissor

✔ ACK cumulativo no receptor

✔ Timeout e retransmissão de pacotes

✔ Simulação de perda de pacotes no receptor

✔ Protocolo de handshake inicial

✔ Encerramento de transmissão com pacote FIN

✔ Estatísticas de transmissão

# Arquitetura do Sistema

O sistema é composto por dois módulos principais:

- 1.Emissor

Responsável por:

Ler o arquivo de entrada
Fragmentar em pacotes
Enviar pacotes via UDP
Controlar janela deslizante (Go-Back-N)
Gerenciar timeout e retransmissão
Finalizar transmissão com pacote FIN

- 2.Receptor

Responsável por:

Receber pacotes via UDP
Validar ordem dos pacotes (expected sequence number)
Simular perda de pacotes com probabilidade p
Enviar ACK cumulativo
Reconstituir o arquivo original
Encerrar recepção ao receber FIN

- Protocolo Utilizado (Go-Back-N)

O protocolo segue o modelo de FSM descrito em Kurose & Ross:

O emissor mantém uma janela de envio de tamanho N
O receptor aceita apenas pacotes em ordem
Pacotes fora de ordem são descartados
ACKs são cumulativos
Em caso de timeout, todos os pacotes da janela são retransmitidos

- Simulação de Perda

Como o ambiente de testes (LAN) não possui perdas reais relevantes, o receptor implementa simulação:

Para cada pacote recebido em ordem:
Gera-se um número aleatório r ∈ [0,1)
Se r < p, o pacote é descartado silenciosamente
Caso contrário, o pacote é processado normalmente
# Importante:

Apenas pacotes em ordem são sujeitos à simulação
Pacotes fora de ordem são descartados automaticamente pelo GBN

- Estatísticas Geradas

Ao final da execução do receptor, são exibidos:

Total de pacotes recebidos e gravados

Total de pacotes perdidos (simulados)

Total de pacotes fora de ordem

- Formato dos Pacotes

O sistema utiliza a seguinte estrutura de pacotes:

DATA → transporte de dados do arquivo
ACK → confirmação cumulativa
HANDSHAKE → negociação inicial
FIN → sinal de término da transmissão
- Como Compilar
### Alternativa rápida (Windows)
terminal 1 dentro do repositório do trabalho:

>compilar.bat  
>rodar_receptor.bat

terminal 2 dentro do repositório do trabalho:

>rodar_emissor.bat <arquivo_origem> <ip:destino> <tamanho_janela> <prob_perda>
exemplo: .\rodar_emissor.bat teste.bin 127.0.0.1:C:\temp\teste_recebido.bin 8 0.1

Compile os arquivos Java:

javac emissor/*.java receptor/*.java protocolo/*.java

▶️ Como Executar:

Receptor:
>java receptor.Receptor

Emissor:

>java emissor.Emissor <arquivo_origem> <ip:destino> <tamanho_janela> <probabilidade_perda>

Exemplo:

java emissor.Emissor arquivo.pdf 127.0.0.1:/saida.pdf 4 0.2

- Exemplo de Parâmetros

- Parâmetro	Descrição

- arquivo_origem	Arquivo a ser enviado

- ip:destino	IP do receptor + caminho do arquivo

- tamanho_janela	
- Tamanho da janela do Go-Back-N
- probabilidade_perda	
- Probabilidade de perda simulada (0 a 1)

- Autor: Enzo Maranezi

Projeto desenvolvido para a disciplina de Redes de Computadores — UNIFAL-MG