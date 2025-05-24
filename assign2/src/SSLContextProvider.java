import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.FileInputStream;
import java.security.KeyStore;

public class SSLContextProvider {

    public static SSLContext getServerSSLContext(String keystorePath, String keystorePass,
                                                 String truststorePath, String truststorePass) throws Exception {
        // Load server keystore (contains server's private key)
        KeyStore keyStore = KeyStore.getInstance("JKS");
        try (FileInputStream fis = new FileInputStream(keystorePath)) {
            keyStore.load(fis, keystorePass.toCharArray());
        }

        // Load server truststore (contains trusted client certificates)
        KeyStore trustStore = KeyStore.getInstance("JKS");
        try (FileInputStream fis = new FileInputStream(truststorePath)) {
            trustStore.load(fis, truststorePass.toCharArray());
        }

        // Set up key manager factory
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, keystorePass.toCharArray());

        // Set up trust manager factory
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trustStore);

        // Initialize SSL context
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);

        return sslContext;
    }

    public static SSLContext getClientSSLContext(String keystorePath, String keystorePass,
                                                String truststorePath, String truststorePass) throws Exception {
        // Same implementation as server but with client files
        return getServerSSLContext(keystorePath, keystorePass, truststorePath, truststorePass);
    }
}