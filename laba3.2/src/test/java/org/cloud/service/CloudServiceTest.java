package org.cloud.service;

import org.cloud.service.billing.CloudManager;
import org.cloud.service.exception.DuplicateSubscriptionException;
import org.cloud.service.exception.InsufficientFundsException;
import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.exception.InvalidPhoneException;
import org.cloud.service.exception.InvalidSubscriptionException;
import org.cloud.service.exception.StorageQuotaExceededException;
import org.cloud.service.exception.SubscriptionNotFoundException;
import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;
import org.cloud.service.service.impl.EmailNotification;
import org.cloud.service.service.impl.SmsNotification;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CloudServiceTest {

    private UserCloudStorage user(String tariff, double deposit) {
        UserCloudStorage u = new UserCloudStorage("Подписка " + tariff, 500, tariff);
        u.deposit(deposit);
        return u;
    }

    @Test
    void userPriceIsCalculatedCorrectly() {
        UserCloudStorage u = user(UserCloudStorage.TARIFF_512GB, 5000);
        u.addOption(new BackupOption("Ежедневный бэкап", 50));
        u.addOption(new BackupOption("Почасовой бэкап", 120));

        double price = u.calculateBillingPrice();

        assertEquals(500 * 2.0 + 50 + 120, price, 0.001);
    }

    @Test
    void corporatePriceMultipliedByLicenses() {
        CorporateCloudStorage c = new CorporateCloudStorage(
                "Корпоративная", 500, CorporateCloudStorage.TARIFF_2TB, 5);
        c.addOption(new BackupOption("Ежедневный бэкап", 50));

        assertEquals((500 * 4.0 + 50) * 5, c.calculateBillingPrice(), 0.001);
    }

    @Test
    void negativeBasePriceThrows() {
        assertThrows(InvalidSubscriptionException.class,
                () -> new UserCloudStorage("Сломанная", -300, UserCloudStorage.TARIFF_100GB));
    }

    @Test
    void invalidEmailThrows() throws Exception {
        CloudManager m = new CloudManager(new EmailNotification());

        assertThrows(InvalidEmailException.class,
                () -> m.registerSubscription("not-an-email", user(UserCloudStorage.TARIFF_100GB, 1000)));
    }

    @Test
    void duplicateEmailThrows() throws Exception {
        CloudManager m = new CloudManager(new EmailNotification());
        m.registerSubscription("a@mail.ru", user(UserCloudStorage.TARIFF_100GB, 1000));

        assertThrows(DuplicateSubscriptionException.class,
                () -> m.registerSubscription("a@mail.ru", user(UserCloudStorage.TARIFF_100GB, 1000)));
    }

    @Test
    void unknownEmailThrows() {
        CloudManager m = new CloudManager(new EmailNotification());

        assertThrows(SubscriptionNotFoundException.class,
                () -> m.processPaymentByEmail("nobody@mail.ru"));
    }

    @Test
    void insufficientFundsThrows() throws Exception {
        CloudManager m = new CloudManager(new EmailNotification());
        m.registerSubscription("b@mail.ru", user(UserCloudStorage.TARIFF_512GB, 100));

        assertThrows(InsufficientFundsException.class,
                () -> m.processPaymentByEmail("b@mail.ru"));
    }

    @Test
    void streamAnalyticsWork() {
        UserCloudStorage rich = user(UserCloudStorage.TARIFF_2TB, 15_000);
        UserCloudStorage poor = user(UserCloudStorage.TARIFF_100GB, 500);
        Collection<UserCloudStorage> users = List.of(rich, poor);

        assertEquals(1, Main.findVipClients(users, 10_000).size());
        assertEquals(rich.calculateBillingPrice() + poor.calculateBillingPrice(),
                Main.calculateTotalRevenue(users), 0.001);

        Map<String, Long> byTariff = Main.countByTariff(users);
        assertEquals(1L, byTariff.get(UserCloudStorage.TARIFF_2TB));
        assertEquals(1L, byTariff.get(UserCloudStorage.TARIFF_100GB));
    }

    @Test
    void invalidPhoneThrows() {
        SmsNotification sms = new SmsNotification();
        assertThrows(InvalidPhoneException.class,
                () -> sms.sendNotification("123", "тест"));
        assertThrows(InvalidPhoneException.class,
                () -> sms.sendNotification(null, "тест"));
    }

    @Test
    void storageQuotaExceededThrows() throws Exception {
        CloudManager m = new CloudManager(new EmailNotification());

        UserCloudStorage u = user(UserCloudStorage.TARIFF_100GB, 10_000);
        // подключаем 4 доп. услуги → превышаем лимит (MAX_OPTIONS_FOR_100GB = 3)
        u.addOption(new BackupOption("Ежедневный бэкап", 50));
        u.addOption(new BackupOption("Почасовой бэкап", 120));
        u.addOption(new BackupOption("Еженедельный бэкап", 20));
        u.addOption(new BackupOption("Архивный бэкап", 30));

        m.registerSubscription("quota@mail.ru", u);

        assertThrows(StorageQuotaExceededException.class,
                () -> m.processPaymentByEmail("quota@mail.ru"));
    }
}