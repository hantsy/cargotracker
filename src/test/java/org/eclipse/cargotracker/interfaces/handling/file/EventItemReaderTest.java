package org.eclipse.cargotracker.interfaces.handling.file;

import org.eclipse.cargotracker.domain.model.handling.HandlingEvent;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventItemReaderTest {

    @Test
    void acceptsVoyagesOnlyForLoadAndUnload() {
        var load = EventItemReader.parseLine("2/22/2021 2:00 PM,ABC123,0200T,USNYC,LOAD");
        assertThat(load.completionTime()).isEqualTo(LocalDateTime.of(2021, 2, 22, 14, 0));
        assertThat(load.voyageNumber().number()).isEqualTo("0200T");

        var received = EventItemReader.parseLine("2/22/2021 1:0 PM,ABC123,,USNYC,RECEIVE");
        assertThat(received.type()).isEqualTo(HandlingEvent.Type.RECEIVE);
        assertThat(received.voyageNumber()).isNull();
    }

    @Test
    void malformedRowsAreSkippableAndPreserveTheRejectedInput() {
        for (String row : List.of(
                "invalid,data,line",
                "2/30/2021 2:00 PM,ABC123,0200T,USNYC,LOAD",
                "2/22/2021 2:00 PM, ,0200T,USNYC,LOAD",
                "2/22/2021 2:00 PM,ABC123,,USNYC,LOAD",
                "2/22/2021 2:00 PM,ABC123,  ,USNYC,UNLOAD",
                "2/22/2021 2:00 PM,ABC123,0200T,USNYC,CLAIM",
                "2/22/2021 2:00 PM,ABC123,,00123,RECEIVE",
                "2/22/2021 2:00 PM,ABC123,,USNYC,OTHER",
                "2/22/2021 2:00 PM,ABC123,,USNYC,RECEIVE,")) {
            assertThatThrownBy(() -> EventItemReader.parseLine(row))
                    .as(row)
                    .isInstanceOfSatisfying(EventLineParseException.class,
                            error -> assertThat(error.getLine()).isEqualTo(row));
        }
    }
}
