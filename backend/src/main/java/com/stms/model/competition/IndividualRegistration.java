package com.stms.model.competition;

import com.stms.model.user.User;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * IndividualRegistration – a registration made by one user (CRC card "IndividualRegistration").
 * Association: IndividualRegistration made by 1 User.
 */
@Entity
@DiscriminatorValue("INDIVIDUAL")
public class IndividualRegistration extends Registration {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    protected IndividualRegistration() {
    }

    IndividualRegistration(Tournament tournament, User user) {
        super(tournament);
        this.user = user;
    }

    /** R2 – send message to the User to receive a registration-confirmation notification. */
    @Override
    public void sendConfirmation() {
        user.receiveNotification(confirmationText());
    }

    public User getUser() {
        return user;
    }
}
