# Generate server keystore with private key
keytool -genkeypair -alias chatserver -keyalg RSA -keysize 2048 -validity 50 -keystore server.keystore -storepass serverpass -keypass serverpass -dname "CN=server, O=FEUP App, C=PT"

# Export server certificate
keytool -exportcert -alias chatserver -keystore server.keystore -storepass serverpass -file server.cer

# Generate client keystore with private key
keytool -genkeypair -alias chatclient -keyalg RSA -keysize 2048 -validity 50 -keystore client.keystore -storepass clientpass -keypass clientpass -dname "CN=client, O=FEUP App, C=PT"

# Export client certificate
keytool -exportcert -alias chatclient -keystore client.keystore -storepass clientpass -file client.cer

# Create client truststore and import server certificate
keytool -importcert -alias chatserver -file server.cer -keystore client.truststore -storepass 123456 -noprompt

# Create server truststore and import client certificate
keytool -importcert -alias chatclient -file client.cer -keystore server.truststore -storepass 123456 -noprompt