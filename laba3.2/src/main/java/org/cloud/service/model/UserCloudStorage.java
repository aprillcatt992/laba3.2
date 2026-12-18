package org.cloud.service.model;

import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class UserCloudStorage extends CloudStorage {

    public UserCloudStorage(String name, double basePrice, String tariff) {
        super(name, basePrice, tariff);
    }

    @Override
    public double calculateBillingPrice() {
        double optionsSum = 0;
        for (BackupOption option : appliedOptions) {
            optionsSum += option.getCost();
        }
        return getBasePrice() * coefficientFor(getTariff()) + optionsSum;
    }
}