package com.chatbot.bula.domains.bidding;

import com.chatbot.bula.domains.uploadedfile.identification.IdentificationModel;
import com.chatbot.bula.mappers.BiddingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BiddingService {

    private final BiddingRepository biddingRepository;
    private final BiddingMapper biddingMapper;
    private final IdentificationModel identificationModel;

    @Transactional
    public Optional<BiddingEntity> register(BiddingDetails details, boolean fromNotice) {
        if (!details.identifiesBidding()) {
            return Optional.empty();
        }

        biddingRepository.waitForOtherRegistrations();

        BiddingEntity identified = biddingMapper.toEntity(details);
        BiddingEntity bidding = biddingRepository.findByNumberOrProcess(details.number(), details.year(), details.processNumber())
                .stream()
                .filter(registered -> isSameModality(registered, identified))
                .filter(registered -> isSameAgency(registered, identified))
                .findFirst()
                .map(registered -> update(registered, identified, fromNotice))
                .orElse(identified);

        return Optional.of(biddingRepository.save(bidding));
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
