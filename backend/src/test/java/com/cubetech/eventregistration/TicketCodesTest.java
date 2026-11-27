package com.cubetech.eventregistration;

import com.cubetech.eventregistration.service.TicketCodes;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class TicketCodesTest {
    @Test
    void generatesCanonicalCodesAndAcceptsCaseAndSeparatorsForManualEntry() {
        TicketCodes codes = new TicketCodes();
        var samples = new HashSet<String>();
        for (int index = 0; index < 1000; index++) {
            String code = codes.generate();
            assertThat(codes.isValid(code)).isTrue();
            samples.add(code);
        }
        assertThat(samples).hasSize(1000);
        assertThat(codes.normalize(" abcd-ef gh ")).isEqualTo("ABCDEFGH");
        assertThat(codes.isValid("CDM000001")).isFalse();
    }
}
