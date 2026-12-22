package com.bigsinger.tvsuite;

import org.junit.Test;
import static org.junit.Assert.*;

public class ModeTest {
    @Test public void initialAndInvalidModesDefaultToSamba() {
        assertSame(Mode.SAMBA, Mode.restore(null));
        assertSame(Mode.SAMBA, Mode.restore("obsolete"));
    }

    @Test public void modesHaveStableOrderAndKeys() {
        assertArrayEquals(new Mode[]{Mode.SAMBA, Mode.WEB, Mode.GITHUB}, Mode.values());
        assertSame(Mode.SAMBA, Mode.restore("SAMBA"));
        assertSame(Mode.WEB, Mode.restore("WEB"));
        assertSame(Mode.GITHUB, Mode.restore("GITHUB"));
    }
}
