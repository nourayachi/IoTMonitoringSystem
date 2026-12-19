package iot.messaging;

import javax.jms.Connection;
import javax.jms.Session;
import org.apache.activemq.ActiveMQConnectionFactory;

public final class JmsSupport {
    public static final String BROKER_URL = System.getenv().getOrDefault("ACTIVEMQ_URL", "tcp://localhost:61616");
    private JmsSupport() {}
    public static Connection openConnection() throws Exception {
        ActiveMQConnectionFactory factory = new ActiveMQConnectionFactory(BROKER_URL);
        Connection connection = factory.createConnection();
        connection.start();
        return connection;
    }
    public static Session newSession(Connection connection) throws Exception {
        return connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
    }
}
