package org.cloud.service;

import net.datafaker.Faker;
import org.cloud.service.model.BackupOption;
import org.cloud.service.model.UserCloudStorage;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class Main {

    public static void main(String[] args) {
        Faker faker = new Faker(new Locale("ru"));

        List<BackupOption> catalog = List.of(
                new BackupOption("Ежедневный бэкап", 50),
                new BackupOption("Почасовой бэкап", 120),
                new BackupOption("Еженедельный бэкап", 20));
        List<String> tariffs = List.of(
                UserCloudStorage.TARIFF_100GB,
                UserCloudStorage.TARIFF_512GB,
                UserCloudStorage.TARIFF_2TB);

        Map<String, UserCloudStorage> users = new HashMap<>();
        for (int i = 0; i < 50; i++) {
            String tariff = tariffs.get(faker.number().numberBetween(0, tariffs.size()));
            UserCloudStorage user = new UserCloudStorage("Подписка " + tariff, 500, tariff);
            for (BackupOption option : catalog) {
                if (faker.bool().bool()) {
                    user.addOption(option);
                }
            }
            user.deposit(faker.number().numberBetween(0, 20_000));
            users.put(faker.internet().emailAddress(), user);
        }
        System.out.println("Сгенерировано пользователей: " + users.size());
        System.out.println();

        // === НОВОЕ: вывод информации про каждого клиента ===
        System.out.println("=== СПИСОК КЛИЕНТОВ (email | подписка | сумма покупки) ===");
        users.forEach((email, u) -> System.out.printf("%-30s | %-18s | %10.2f руб.%n",
                email, u.getName(), u.calculateBillingPrice()));
        System.out.println();

        List<UserCloudStorage> vipClients = findVipClients(users.values(), 10_000);
        System.out.println("VIP-клиентов (баланс >= 10000): " + vipClients.size());
        System.out.println();

        double totalRevenue = calculateTotalRevenue(users.values());
        System.out.printf("Суммарная выручка со всех подписок: %.2f%n", totalRevenue);
        System.out.println();

        Map<String, Long> byTariff = countByTariff(users.values());
        byTariff.forEach((t, c) -> System.out.println("Тариф " + t + " -> " + c + " клиентов"));
        System.out.println();

        users.values().stream()
                .max(Comparator.comparingDouble(UserCloudStorage::getBalance))
                .ifPresent(u -> System.out.println("Клиент с максимальным балансом: " + u));
    }

    /** VIP-клиенты: баланс не ниже порога, отсортированы по убыванию баланса. */
    public static List<UserCloudStorage> findVipClients(Collection<UserCloudStorage> users, double minBalance) {
        return users.stream()
                .filter(u -> u.getBalance() >= minBalance)
                .sorted(Comparator.comparingDouble(UserCloudStorage::getBalance).reversed())
                .collect(Collectors.toList());
    }

    /** Суммарная стоимость всех подписок. */
    public static double calculateTotalRevenue(Collection<UserCloudStorage> users) {
        return users.stream()
                .mapToDouble(UserCloudStorage::calculateBillingPrice)
                .sum();
    }

    /** Распределение клиентов по тарифам: ключ — тариф, значение — сколько раз встретился. */
    public static Map<String, Long> countByTariff(Collection<UserCloudStorage> users) {
        return users.stream()
                .collect(Collectors.groupingBy(UserCloudStorage::getTariff, Collectors.counting()));
    }
}