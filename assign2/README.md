# Assignment 2 - CPD

## Project Description
This project is part of the second assignment for the CPD course. The main objective is to implement a multi-user chat system with support for multiple rooms and user management.

## Implemented Features
- **Chat Server**: A server that accepts connections from multiple clients and manages communication between them.
- **Chat Client**: A client that allows users to connect to the server and send messages.
- **Message Broadcasting**: The server broadcasts messages to all connected clients in the same room.
- **Virtual Threads**: The server uses virtual threads to handle multiple clients simultaneously.
- **Message Validation**: The server validates messages before processing them.
- **Chat Rooms**: Users can create and join different chat rooms.
- **Command System**: Support for commands like /join, /leave, /list, and /help.
- **Concurrency Management**: Custom implementation of thread-safe collections using explicit locks from java.util.concurrent.locks instead of synchronized methods or thread-safe collections.
- **Client Timeout Handling**: Detection and cleanup of disconnected clients.

## How to Run
1. Make sure you have Java 21 or newer installed.
2. Navigate to the project directory:
   ```bash
   cd assign2
   ```
3. Generate the certificates for secure communication:
   ```bash
   gen_keys.sh
   ```
4. Compile the code:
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
1. After starting the server, start multiple client instances.
2. Enter a username for each client when prompted.
3. The system will display available chat rooms automatically.
4. Use these commands to test the chat room functionality:
   - `/join room1` - Join a room named "room1"
   - `/list` - See all available rooms
   - `/leave` - Leave the current room
   - `/logout` - Reauthenticate as a different user
   - `/help` - See all available commands
5. Send messages in a room and verify that only clients in the same room receive them.
6. Test message validation by sending:
   - Empty messages
   - Very long messages (>1000 characters)
   - Messages with inappropriate content
7. Test concurrency by connecting multiple clients simultaneously and sending messages rapidly.
8. To test broken TCP connections, you can simulate a client with the following commands:
    ```bash
    # For Linux
    # Block the connection to the server
    sudo iptables -A OUTPUT -p tcp --dport 12345 -j REJECT --reject-with tcp-reset
    # Reset the connection
    sudo iptables -D OUTPUT -p tcp --dport 12345 -j REJECT --reject-with tcp-reset
    ```

## Concurrency Implementation
This implementation focuses on robust concurrency management:
- Uses `ReadWriteLock` and `ReentrantLock` from `java.util.concurrent.locks` for thread-safe access to shared collections
- Avoids using `synchronized` keyword or thread-safe collections from `java.util.concurrent`
- Implements fine-grained locking with read locks for operations that don't modify data
- Uses write locks for operations that modify shared data
- Employs Java virtual threads to minimize thread overhead
- Handles slow clients by processing messages asynchronously
- Includes timeout detection to prevent blocked I/O operations
- Implements a maintenance thread to clean up disconnected clients

## Project Structure
- `src/`: Contains the source code for the project.
  - `ChatServer.java`: Implementation of the chat server.
  - `ChatClient.java`: Implementation of the chat client.
  - `ClientHandler.java`: Manages communication with each client.
  - `ChatRoom.java`: Manages chat rooms and message broadcasting.
  - `ChatBot.java`: Implements a AI bot for automatic responses.
  - `User.java`: Represents a user in the chat system.
  - `UserDatabase.java`: Manages user data and authentication.
  - `SSLContextProvider.java`: Provides SSL context for secure communication.
  - `AuthToken.java`: Handles user authentication tokens.
  - `TokenManager.java`: Manages authentication tokens for users.
  - `UserSession.java`: Manages user sessions and timeouts.
- `users.dat`: Encrypted file to store user information (which is hashed using PBKDF2).
- `doc/`: Directory for documentation.

## Next Steps
- Add persistent user authentication and registration.
- Implement private messaging between users.
- Add support for file sharing.
- Implement a graphical user interface.

## Contributors
- João Pedro Martinho
- Hugo Cruz
- Ricardo Peralta

