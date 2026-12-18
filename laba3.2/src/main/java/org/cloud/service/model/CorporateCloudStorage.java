package org.cloud.service.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import org.cloud.service.exception.InvalidSubscriptionException;

@Getter
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class CorporateCloudStorage extends CloudStorage {

    private final int activeLicensesCount;

    public CorporateCloudStorage(String name, double basePrice, String tariff, int activeLicensesCount) {
        super(name, basePrice, tariff);
        if (activeLicensesCount < 1) {
            throw new InvalidSubscriptionException("Количество лицензий должно быть не меньше 1: " + activeLicensesCount);
        }
        this.activeLicensesCount = activeLicensesCount;
    }

    @Override
    public double calculateBillingPrice() {
        double optionsSum = 0;
        for (BackupOption option : appliedOptions) {
            optionsSum += option.getCost();
        }
        return (getBasePrice() * coefficientFor(getTariff()) + optionsSum) * activeLicensesCount;
    }
}