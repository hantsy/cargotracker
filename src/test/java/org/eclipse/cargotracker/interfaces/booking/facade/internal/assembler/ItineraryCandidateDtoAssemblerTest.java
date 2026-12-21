package org.eclipse.cargotracker.interfaces.booking.facade.internal.assembler;

import org.eclipse.cargotracker.application.LocationNotFoundException;
import org.eclipse.cargotracker.application.VoyageNotFoundException;
import org.eclipse.cargotracker.domain.model.cargo.Itinerary;
import org.eclipse.cargotracker.domain.model.cargo.Leg;
import org.eclipse.cargotracker.domain.model.location.Location;
import org.eclipse.cargotracker.domain.model.location.LocationRepository;
import org.eclipse.cargotracker.domain.model.location.SampleLocations;
import org.eclipse.cargotracker.domain.model.location.UnLocode;
import org.eclipse.cargotracker.domain.model.voyage.SampleVoyages;
import org.eclipse.cargotracker.domain.model.voyage.VoyageNumber;
import org.eclipse.cargotracker.domain.model.voyage.VoyageRepository;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.LegDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.LocationDto;
import org.eclipse.cargotracker.interfaces.booking.facade.dto.RouteCandidateDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ItineraryCandidateDtoAssemblerTest {
    @Test
    public void testToDto() {
        final ItineraryCandidateDtoAssembler assembler = new ItineraryCandidateDtoAssembler();

        final Location origin = SampleLocations.STOCKHOLM;
        final Location destination = SampleLocations.MELBOURNE;

        final Itinerary itinerary =
                new Itinerary(
                        Arrays.asList(
                                new Leg(
                                        SampleVoyages.CM001,
                                        origin,
                                        SampleLocations.SHANGHAI,
                                        LocalDateTime.now(),
                                        LocalDateTime.now()),
                                new Leg(
                                        SampleVoyages.CM001,
                                        SampleLocations.ROTTERDAM,
                                        destination,
                                        LocalDateTime.now(),
                                        LocalDateTime.now())));

        final RouteCandidateDto dto = assembler.toDto(itinerary);

        assertThat(dto.legs()).hasSize(2);
        var legDTO = dto.legs().get(0);
        assertThat(legDTO.voyageNumber()).isEqualTo("CM001");
        assertThat(legDTO.fromNameAndUnLcode()).contains("SESTO");
        assertThat(legDTO.toNameAndUnLocode()).contains("CNSHA");

        legDTO = dto.legs().get(1);
        assertThat(legDTO.voyageNumber()).isEqualTo("CM001");
        assertThat(legDTO.fromNameAndUnLcode()).contains("NLRTM");
        assertThat(legDTO.toNameAndUnLocode()).contains("AUMEL");
    }

    @Test
    void rejectsCandidatesWithMissingVoyagesOrLocations() {
        var assembler = new ItineraryCandidateDtoAssembler();
        var voyages = mock(VoyageRepository.class);
        var locations = mock(LocationRepository.class);
        var start = LocalDateTime.now();
        var leg = new LegDto("CM001", new LocationDto("SESTO", "Stockholm"),
                new LocationDto("FIHEL", "Helsinki"), start, start.plusDays(1));
        var candidate = new RouteCandidateDto(List.of(leg));

        assertThatExceptionOfType(VoyageNotFoundException.class)
                .isThrownBy(() -> assembler.fromDto(candidate, voyages, locations))
                .withMessageContaining("CM001");

        when(voyages.find(new VoyageNumber("CM001"))).thenReturn(Optional.of(SampleVoyages.CM001));
        assertThatExceptionOfType(LocationNotFoundException.class)
                .isThrownBy(() -> assembler.fromDto(candidate, voyages, locations))
                .withMessageContaining("SESTO");
    }

    @Test
    public void testFromDto() {
        final ItineraryCandidateDtoAssembler assembler = new ItineraryCandidateDtoAssembler();

        var legs = new ArrayList<LegDto>();
        legs.add(
                new LegDto(
                        "CM001",
                        new LocationDto("AAAAA", "A"),
                        new LocationDto("BBBBB", "B"),
                        LocalDateTime.now(),
                        LocalDateTime.now()));
        legs.add(
                new LegDto(
                        "CM001",
                        new LocationDto("BBBBB", "B"),
                        new LocationDto("CCCCC", "C"),
                        LocalDateTime.now(),
                        LocalDateTime.now()));

        final LocationRepository locationRepository = mock(LocationRepository.class);
        when(locationRepository.find(new UnLocode("AAAAA"))).thenReturn(Optional.of(SampleLocations.HONGKONG));
        when(locationRepository.find(new UnLocode("BBBBB"))).thenReturn(Optional.of(SampleLocations.TOKYO));
        when(locationRepository.find(new UnLocode("CCCCC"))).thenReturn(Optional.of(SampleLocations.CHICAGO));

        final VoyageRepository voyageRepository = mock(VoyageRepository.class);
        when(voyageRepository.find(new VoyageNumber("CM001"))).thenReturn(Optional.of(SampleVoyages.CM001));

        // Tested call
        final Itinerary itinerary =
                assembler.fromDto(
                        new RouteCandidateDto(legs), voyageRepository, locationRepository);

        assertThat(itinerary).isNotNull();
        assertThat(itinerary.legs()).isNotNull();
        assertThat(itinerary.legs()).hasSize(2);

        final Leg leg1 = itinerary.legs().get(0);
        assertThat(leg1).isNotNull();
        assertThat(leg1.getLoadLocation()).isEqualTo(SampleLocations.HONGKONG);
        assertThat(leg1.getUnloadLocation()).isEqualTo(SampleLocations.TOKYO);

        final Leg leg2 = itinerary.legs().get(1);
        assertThat(leg2).isNotNull();
        assertThat(leg2.getLoadLocation()).isEqualTo(SampleLocations.TOKYO);
        assertThat(leg2.getUnloadLocation()).isEqualTo(SampleLocations.CHICAGO);
    }
}
