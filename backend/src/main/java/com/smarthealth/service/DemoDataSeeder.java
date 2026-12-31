package com.smarthealth.service;

import com.smarthealth.model.Drug;
import com.smarthealth.model.Role;
import com.smarthealth.model.ScheduleSlot;
import com.smarthealth.model.User;
import com.smarthealth.model.repo.DrugRepository;
import com.smarthealth.model.repo.ScheduleSlotRepository;
import com.smarthealth.model.repo.UserRepository;
import com.smarthealth.model.repo.WhitelistEntryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Component
public class DemoDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final WhitelistEntryRepository whitelistRepository;
    private final ScheduleSlotRepository slotRepository;
    private final DrugRepository drugRepository;
    private final AuthService authService;
    private final WhitelistService whitelistService;
    private final PrivacyCryptoService cryptoService;

    public DemoDataSeeder(UserRepository userRepository,
                          WhitelistEntryRepository whitelistRepository,
                          ScheduleSlotRepository slotRepository,
                          DrugRepository drugRepository,
                          AuthService authService,
                          WhitelistService whitelistService,
                          PrivacyCryptoService cryptoService) {
        this.userRepository = userRepository;
        this.whitelistRepository = whitelistRepository;
        this.slotRepository = slotRepository;
        this.drugRepository = drugRepository;
        this.authService = authService;
        this.whitelistService = whitelistService;
        this.cryptoService = cryptoService;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            User admin = createStaff("admin1", "13900000001", "王管事", "140105198001010011", Role.ADMIN, "信息科");
            User doctor = createStaff("doctor1", "13900000002", "李明医", "140105198205050022", Role.DOCTOR, "呼吸内科");
            User doctor2 = createStaff("doctor2", "13900000005", "周胃肠", "140105198406060055", Role.DOCTOR, "消化内科");
            createStaff("pharmacist1", "13900000003", "陈审药", "140105198608080033", Role.PHARMACIST, "药学部");
            createStaff("pharmacy1", "13900000004", "赵核销", "140105199009090044", Role.PHARMACY_STAFF, "院外合作药房");

            if (whitelistRepository.count() == 0) {
                whitelistService.addPatientWhitelist(admin.getId(), "测试患者甲", "140105199501011234");
                whitelistService.addPatientWhitelist(admin.getId(), "测试患者乙", "14010519920308432X");
            }

            if (slotRepository.count() == 0) {
                for (int d = 1; d <= 5; d++) {
                    LocalDate date = LocalDate.now().plusDays(d);
                    slotRepository.save(buildSlot(doctor.getId(), "李*医", "呼吸内科", date, "上午 09:00-11:30", LocalTime.of(9, 0), 300, new BigDecimal("25.00")));
                    slotRepository.save(buildSlot(doctor2.getId(), "周*肠", "消化内科", date, "下午 14:30-17:00", LocalTime.of(14, 30), 300, new BigDecimal("25.00")));
                }
            }
        }

        if (drugRepository.count() == 0) {
            drugRepository.saveAll(List.of(
                    buildDrug("D001", "阿莫西林胶囊", "0.25g*24粒", "NORMAL", true, 3, "阿莫西林", "青霉素"),
                    buildDrug("D002", "对乙酰氨基酚片", "0.5g*12片", "NORMAL", true, 4, "对乙酰氨基酚", null),
                    buildDrug("D003", "复方氨酚烷胺胶囊", "12粒/盒", "NORMAL", true, 2, "对乙酰氨基酚", null),
                    buildDrug("D004", "蓝芩口服液", "10ml*6支", "NORMAL", true, 3, "板蓝根/黄芩", null),
                    buildDrug("D901", "吗啡缓释片", "30mg*10片", "NARCOTIC", false, 2, "硫酸吗啡", null),
                    buildDrug("D902", "地西泮片", "2.5mg*20片", "PSYCHOTROPIC", false, 2, "地西泮", null),
                    buildDrug("D903", "含可待因复方口服液", "100ml/瓶", "SPECIAL_COMPOUND", false, 3, "磷酸可待因", null),
                    buildDrug("D904", "门冬胰岛素注射液（冷藏）", "3ml:300单位", "COLD_CHAIN", false, 3, "门冬胰岛素", null)
            ));
        }
    }

    private User createStaff(String username, String phone, String realName, String idCard, Role role, String dept) {
        User u = new User();
        u.setUsername(username);
        u.setPhoneEncrypted(cryptoService.encrypt(phone));
        u.setPhoneHash(cryptoService.sha256Hex(phone));
        u.setPhoneMasked(cryptoService.maskPhone(phone));
        u.setPasswordHash(authService.encodePassword("MedDemo@2026"));
        u.setRole(role);
        u.setDepartment(dept);
        u.setRealNameEncrypted(cryptoService.encrypt(realName));
        u.setRealNameMasked(cryptoService.maskName(realName));
        u.setIdCardEncrypted(cryptoService.encrypt(idCard));
        u.setIdCardHash(cryptoService.sha256Hex(idCard));
        u.setIdCardMasked(cryptoService.maskIdCard(idCard));
        u.setVerified(true);
        u.setStatus("ACTIVE");
        return userRepository.save(u);
    }

    private ScheduleSlot buildSlot(Long doctorId, String doctorName, String dept, LocalDate date,
                                   String period, LocalTime time, int quota, BigDecimal fee) {
        ScheduleSlot s = new ScheduleSlot();
        s.setDoctorId(doctorId);
        s.setDoctorName(doctorName);
        s.setDepartment(dept);
        s.setSlotDate(date);
        s.setTimePeriod(period);
        s.setStartTime(LocalDateTime.of(date, time));
        s.setTotalQuota(quota);
        s.setRemainingQuota(quota);
        s.setFee(fee);
        return s;
    }

    private Drug buildDrug(String code, String name, String spec, String category,
                           boolean allowed, int maxDailyDose, String ingredient, String allergyTag) {
        Drug d = new Drug();
        d.setDrugCode(code);
        d.setDrugName(name);
        d.setSpecification(spec);
        d.setCategory(category);
        d.setOnlineTransferAllowed(allowed);
        d.setMaxDailyDose(maxDailyDose);
        d.setActiveIngredient(ingredient);
        d.setAllergyTag(allergyTag);
        return d;
    }
}
