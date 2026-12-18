package org.cloud.service.billing;

import lombok.extern.slf4j.Slf4j;
import org.cloud.service.exception.DuplicateSubscriptionException;
import org.cloud.service.exception.InsufficientFundsException;
import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.exception.StorageQuotaExceededException;
import org.cloud.service.exception.SubscriptionNotFoundException;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.service.NotificationService;

import java.util.HashMap;
import java.util.Map;

@Slf4j
public class CloudManager {

    private static final int MAX_OPTIONS_FOR_100GB = 3;

    private static int totalOrdersCount = 0;
    private static double totalRevenue = 0.0;

    private final NotificationService notificationService;
    private final Map<String, CloudStorage> database = new HashMap<>();

    public CloudManager(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    public void registerSubscription(String email, CloudStorage sub) throws DuplicateSubscriptionException {
        if (!isValidEmail(email)) {
            log.warn("Некорректный email при регистрации: {}", email);
            throw new InvalidEmailException("Некорректный email: \"" + email + "\"");
        }
        if (database.containsKey(email)) {
            log.warn("Попытка повторной регистрации email: {}", email);
            throw new DuplicateSubscriptionException("Email " + email + " уже зарегистрирован в системе!");
        }
        database.put(email, sub);
        log.info("Зарегистрирована подписка: email={}, tariff={}, price={}",
                email, sub.getTariff(), sub.calculateBillingPrice());
    }

    public void processPaymentByEmail(String email)
            throws SubscriptionNotFoundException,
            InsufficientFundsException,
            StorageQuotaExceededException {

        CloudStorage sub = database.get(email);
        if (sub == null) {
            log.error("Оплата не выполнена — пользователь не найден: {}", email);
            throw new SubscriptionNotFoundException(
                    "Пользователь с email " + email + " не зарегистрирован в CloudService!");
        }

        if (CloudStorage.TARIFF_100GB.equals(sub.getTariff())
                && sub.getAppliedOptions().size() > MAX_OPTIONS_FOR_100GB) {
            log.warn("Превышена квота доп. услуг: email={}, options={}",
                    email, sub.getAppliedOptions().size());
            throw new StorageQuotaExceededException(
                    "Превышена квота хранилища для " + email
                            + ": на тарифе " + CloudStorage.TARIFF_100GB
                            + " допускается не более " + MAX_OPTIONS_FOR_100GB
                            + " доп. услуг, подключено " + sub.getAppliedOptions().size());
        }

        double price = sub.calculateBillingPrice();
        if (sub.getBalance() < price) {
            log.warn("Недостаточно средств: email={}, balance={}, price={}",
                    email, sub.getBalance(), price);
            throw new InsufficientFundsException("Недостаточно средств: баланс "
                    + sub.getBalance() + ", требуется " + price);
        }

        sub.charge(price);
        totalOrdersCount++;
        totalRevenue += price;

        log.info("Оплата выполнена: email={}, amount={}, totalRevenue={}", email, price, totalRevenue);
        notificationService.sendNotification(email,
                "Оплачена подписка \"" + sub.getName() + "\" (тариф " + sub.getTariff()
                        + "). Сумма: " + price + " руб.");
    }

    public int getDatabaseSize() {
        return database.size();
    }

    public static void printGlobalStats() {
        log.info("========== ОБЩАЯ СТАТИСТИКА ==========");
        log.info("Всего заказов : {}", totalOrdersCount);
        log.info("Общая выручка : {}", totalRevenue);
        log.info("======================================");
    }

    private static boolean isValidEmail(String email) {
        return email != null && email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }
}