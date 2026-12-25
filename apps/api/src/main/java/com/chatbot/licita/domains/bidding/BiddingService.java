package com.chatbot.licita.domains.bidding;

import com.chatbot.licita.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.licita.mappers.BiddingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class BiddingService {

    private final BiddingRepository biddingRepository;
    private final BiddingMapper biddingMapper;
    private final IdentificationModel identificationModel;
    private final BiddingIndex biddingIndex;

    @Transactional
    public Optional<BiddingEntity> register(BiddingDetails details, boolean fromNotice) {
        if (!details.identifiesBidding()) {
            return Optional.empty();
        }

        biddingRepository.waitForOtherRegistrations();

        BiddingEntity identified = biddingMapper.toEntity(details);
        BiddingEntity bidding = registeredLike(identified)
                .filter(registered -> registered.getPncpNumber() == null || isSameProcess(registered, identified))
                .filter(registered -> isSameAgency(registered, identified))
                .findFirst()
                .map(registered -> update(registered, identified, fromNotice))
                .orElse(identified);

        return Optional.of(save(bidding));
    }

    @Transactional
    public BiddingEntity registerPublished(BiddingDetails details) {
        biddingRepository.waitForOtherRegistrations();

        BiddingEntity published = biddingMapper.toEntity(details);
        BiddingEntity bidding = registeredLike(published)
                .filter(registered -> isSameProcess(registered, published))
                .filter(registered -> isSameAgency(registered, published))
                .findFirst()
                .map(registered -> update(registered, published, false))
                .orElse(published);

        return save(bidding);
    }

    private BiddingEntity save(BiddingEntity bidding) {
        BiddingEntity saved = biddingRepository.save(bidding);
        biddingIndex.add(saved);

        return saved;
    }

    private Stream<BiddingEntity> registeredLike(BiddingEntity bidding) {
        return biddingRepository.findByNumberOrProcess(bidding.getNumber(), bidding.getYear(), bidding.getProcessNumber())
                .stream()
                .filter(registered -> isSameModality(registered, bidding));
    }

    private boolean isSameProcess(BiddingEntity registered, BiddingEntity identified) {
        if (registered.getProcessNumber() == null || identified.getProcessNumber() == null) {
            return true;
        }

        return NumberParts.of(registered.getProcessNumber()).startsLike(NumberParts.of(identified.getProcessNumber()));
    }

    private boolean isSameModality(BiddingEntity registered, BiddingEntity identified) {
        if (registered.getModality() == null || identified.getModality() == null) {
            return true;
        }

        return firstWord(registered.getModality()).equalsIgnoreCase(firstWord(identified.getModality()));
    }

    private String firstWord(String text) {
        return text.split("\\s+", 2)[0];
    }

    private boolean isSameAgency(BiddingEntity registered, BiddingEntity identified) {
        if (registered.getAgencyCnpj() != null && identified.getAgencyCnpj() != null) {
            return registered.getAgencyCnpj().equals(identified.getAgencyCnpj());
        }

        return registered.getAgencyName().equalsIgnoreCase(identified.getAgencyName())
                || identificationModel.isSameAgency(registered.getAgencyName(), identified.getAgencyName());
    }

    private BiddingEntity update(BiddingEntity registered, BiddingEntity identified, boolean fromNotice) {
        if (!fromNotice) {
            biddingMapper.copyFilledFields(registered, identified);
        }

        biddingMapper.copyFilledFields(identified, registered);

        return registered;
    }

}
