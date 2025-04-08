# Assignment 2 - CPD

## Descrição do Projeto
Este projeto faz parte do segundo assignment da disciplina de CPD. O objetivo principal é implementar um sistema de chat multiusuário com suporte a múltiplas salas e gerenciamento de usuários.

## Funcionalidades Implementadas
- **Servidor de Chat**: Um servidor que aceita conexões de múltiplos clientes e gerencia a comunicação entre eles.
- **Cliente de Chat**: Um cliente que permite aos usuários se conectarem ao servidor e enviarem mensagens.
- **Eco de Mensagens**: O servidor atualmente ecoa as mensagens enviadas pelos clientes.
- **Conexões com Threads Virtuais**: O servidor utiliza threads virtuais para lidar com múltiplos clientes simultaneamente.

## Como Executar
1. Certifique-se de ter o Java instalado.
2. Navegue até o diretório do projeto:
   ```bash
   cd assign2
   ```
3. Compile o código:
   ```bash
   javac -d build src/*.java
   ```
4. Inicie o servidor:
   ```bash
   java -cp build ChatServer
   ```
5. Em outro terminal, inicie o cliente:
   ```bash
   java -cp build ChatClient
   ```

## Como Testar
1. Após iniciar o servidor e pelo menos dois clientes, envie mensagens de um cliente para o servidor digitando no terminal do cliente e pressionando Enter.
2. Verifique se:
   - O servidor exibe a mensagem recebida no console.
   - Todos os clientes conectados (esceto o que enviou a mensagem) recebem a mensagem ecoada pelo servidor.
3. Teste com múltiplos clientes conectados simultaneamente para verificar o comportamento do sistema.

## Estrutura do Projeto
- `src/`: Contém o código-fonte do projeto.
  - `ChatServer.java`: Implementação do servidor de chat.
  - `ChatClient.java`: Implementação do cliente de chat.
  - `ClientHandler.java`: Gerencia a comunicação com cada cliente.
- `users.txt`: Arquivo para armazenar informações de usuários (a ser implementado).
- `doc/`: Diretório para documentação.

## Próximos Passos
- Implementar suporte a múltiplas salas de chat.
- Adicionar autenticação e gerenciamento de usuários.
- Melhorar a interface do cliente para suportar comandos e funcionalidades adicionais.

## Contribuidores
- João Pedro Martinho
- Hugo Cruz
- Ricardo Peralta

