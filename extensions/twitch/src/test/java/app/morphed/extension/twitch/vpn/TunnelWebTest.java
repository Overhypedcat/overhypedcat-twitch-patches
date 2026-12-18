package app.morphed.extension.twitch.vpn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.util.concurrent.TimeUnit;

/** How the tunnel finds a host's address. */
public class TunnelWebTest {
    private static final byte[] LOCAL = {10, 2, 0, 2};

    @Test
    public void theNameIsLookedUpOutsideTheTunnelFirst() throws Exception {
        IpStackTest.FakeLink link = new IpStackTest.FakeLink();
        IpStack stack = new IpStack(LOCAL, new byte[]{10, 2, 0, 1}, 1420, link);
        TunnelWeb web = new TunnelWeb(stack, host -> new InetAddress[]{
                InetAddress.getByName("::1"), InetAddress.getByAddress(host, new byte[]{(byte) 151, 101, 2, (byte) 167})});
        assertArrayEquals("its IPv4 address", new byte[]{(byte) 151, 101, 2, (byte) 167}, web.address("gql.twitch.tv"));
        assertNull("nothing asked through the tunnel", link.sent.poll());
        stack.close();
    }

    @Test
    public void theTunnelsOwnDnsIsAskedWhenThePhonesFails() throws Exception {
        IpStackTest.FakeLink link = new IpStackTest.FakeLink();
        IpStack stack = new IpStack(LOCAL, new byte[]{10, 2, 0, 1}, 1420, link);
        TunnelWeb web = new TunnelWeb(stack, host -> {
            throw new IOException("no network");
        });
        Thread asking = new Thread(() -> {
            try {
                web.address("gql.twitch.tv");
            } catch (IOException ignored) {
                // (no answer comes here)
            }
        });
        asking.setDaemon(true);
        asking.start();
        byte[] packet = link.sent.poll(2, TimeUnit.SECONDS);
        assertTrue("a DNS query through the tunnel", packet != null && packet[9] == IpStack.PROTO_UDP);
        assertEquals(53, ((packet[22] & 0xff) << 8) | (packet[23] & 0xff));
        stack.close();
    }

    @Test
    public void ipLiteralsAreTakenAsTheyAre() throws Exception {
        TunnelWeb web = new TunnelWeb(new IpStack(LOCAL, null, 1420, new IpStackTest.FakeLink()), host -> {
            throw new AssertionError("not looked up");
        });
        assertArrayEquals(new byte[]{1, 2, 3, 4}, web.address("1.2.3.4"));
    }
}
