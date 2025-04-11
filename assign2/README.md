# Assignment 2 - CPD

## Project Description
This project is part of the second assignment for the CPD course. The main objective is to implement a multi-user chat system with support for multiple rooms and user management.

## Implemented Features
- **Chat Server**: A server that accepts connections from multiple clients and manages communication between them.
- **Chat Client**: A client that allows users to connect to the server and send messages.
- **Message Broadcasting**: The server broadcasts messages to all connected clients (except the sender).
- **Virtual Threads**: The server uses virtual threads to handle multiple clients simultaneously.
- **Message Validation**: The server validates messages before processing them.

## How to Run
1. Make sure you have Java installed.
2. Navigate to the project directory:
   ```bash
   cd assign2
   ```
3. Compile the code:
   ```bash
   javac -d build src/*.java
   ```
4. Start the server:
   ```bash
   java -cp build ChatServer
   ```
5. In another terminal, start the client:
   ```bash
   java -cp build ChatClient
   ```

## How to Test
1. After starting the server and at least two clients, send messages from one client to the server by typing in the client terminal and pressing Enter.
2. Verify that:
   - The server displays the received message in the console.
   - All connected clients (except the one who sent the message) receive the message from the server.
3. Test with multiple clients connected simultaneously to verify the system's behavior.
4. Test message validation by sending:
   - Empty messages
   - Very long messages (>1000 characters)


## Project Structure
- `src/`: Contains the source code for the project.
  - `ChatServer.java`: Implementation of the chat server.
  - `ChatClient.java`: Implementation of the chat client.
  - `ClientHandler.java`: Manages communication with each client.
- `users.txt`: File to store user information (to be implemented).
- `doc/`: Directory for documentation.

## Next Steps
- Implement support for multiple chat rooms.
- Add authentication and user management.
- Improve the client interface to support commands and additional features.

## Contributors
- João Pedro Martinho
- Hugo Cruz
- Ricardo Peralta

