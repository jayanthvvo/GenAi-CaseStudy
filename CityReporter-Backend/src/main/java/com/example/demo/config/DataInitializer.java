package com.example.demo.config;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.IssueService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final IssueRepository issueRepository;
    private final IssueStatusHistoryRepository statusHistoryRepository;
    private final IssueAttachmentRepository attachmentRepository;
    private final IssueCommentRepository commentRepository;
    private final IssueUpvoteRepository upvoteRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            CategoryRepository categoryRepository,
            IssueRepository issueRepository,
            IssueStatusHistoryRepository statusHistoryRepository,
            IssueAttachmentRepository attachmentRepository,
            IssueCommentRepository commentRepository,
            IssueUpvoteRepository upvoteRepository,
            NotificationRepository notificationRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.issueRepository = issueRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.attachmentRepository = attachmentRepository;
        this.commentRepository = commentRepository;
        this.upvoteRepository = upvoteRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Ensure all existing users have usernames derived from email prefixes
        userRepository.findAll().forEach(u -> {
            if (u.getUsername() == null || u.getUsername().isBlank()) {
                if (u.getEmail() != null && u.getEmail().contains("@")) {
                    u.setUsername(u.getEmail().substring(0, u.getEmail().indexOf('@')).toLowerCase().trim());
                    userRepository.save(u);
                }
            }
        });

        // First: Always purge any old US-based or non-Bengaluru issues from previous runs
        purgeNonBengaluruIssues();

        if (departmentRepository.count() > 0) {
            ensureDefaultStaffMembers();
            logger.info("Municipal departments already initialized.");
            // If all issues were purged or empty, seed fresh Bengaluru issues
            if (issueRepository.count() == 0) {
                seedBengaluruIssuesFromExistingData();
            }
            return;
        }

        logger.info("Seeding initial municipal master data for Bengaluru...");

        // 1. Departments
        Department roadsDept = departmentRepository.save(new Department(
                "Public Works & Roads", "ROADS", "Maintains streets, sidewalks, bridges, and road surface integrity.",
                "roads@citygov.org", 48
        ));

        Department elecDept = departmentRepository.save(new Department(
                "Electrical & Lighting", "ELEC", "Handles public street lighting, traffic signals, and electrical poles.",
                "lighting@citygov.org", 24
        ));

        Department saniDept = departmentRepository.save(new Department(
                "Sanitation & Waste Management", "SANI", "Manages waste collection, illegal dump clearing, and recycling points.",
                "sanitation@citygov.org", 24
        ));

        Department waterDept = departmentRepository.save(new Department(
                "Water & Drainage Works", "WATER", "Manages municipal water piping, sewer lines, stormwater drains, and flood mitigation.",
                "water@citygov.org", 16
        ));

        // 2. Categories
        Category catPothole = categoryRepository.save(new Category(
                "Potholes & Road Damage", "ROADS_POTHOLE", roadsDept, Priority.HIGH, 48, "https://cdn-icons-png.flaticon.com/512/2855/2855577.png"
        ));

        Category catStreetlight = categoryRepository.save(new Category(
                "Broken Streetlights", "ELEC_LIGHT", elecDept, Priority.MEDIUM, 24, "https://cdn-icons-png.flaticon.com/512/1005/1005141.png"
        ));

        Category catGarbage = categoryRepository.save(new Category(
                "Garbage & Illegal Dumping", "SANI_GARBAGE", saniDept, Priority.MEDIUM, 24, "https://cdn-icons-png.flaticon.com/512/3299/3299935.png"
        ));

        Category catWater = categoryRepository.save(new Category(
                "Water Leakage & Drainage Blockage", "WATER_DRAIN", waterDept, Priority.HIGH, 16, "https://cdn-icons-png.flaticon.com/512/3105/3105807.png"
        ));

        categoryRepository.save(new Category(
                "Damaged Footpaths & Sidewalks", "ROADS_SIDEWALK", roadsDept, Priority.LOW, 72, "https://cdn-icons-png.flaticon.com/512/168/168814.png"
        ));

        // 3. Demo Users
        User admin = new User("admin@citygov.org", passwordEncoder.encode("Admin#2026"), "City Admin Officer", "+91-98800-00001", Role.ROLE_ADMIN);
        userRepository.save(admin);

        User commissioner = new User("commissioner@citygov.org", passwordEncoder.encode("Admin#2026"), "Zonal Commissioner BBMP", "+91-98800-00099", Role.ROLE_ADMIN);
        commissioner.setUsername("commissioner");
        userRepository.save(commissioner);

        User staffRoads = new User("staff.roads@citygov.org", passwordEncoder.encode("Staff#2026"), "Robert Vance (Roads Crew)", "+91-98800-00002", Role.ROLE_STAFF);
        staffRoads.setDepartment(roadsDept);
        userRepository.save(staffRoads);

        User staffElec = new User("staff.elec@citygov.org", passwordEncoder.encode("Staff#2026"), "Sarah Connor (Elec Crew)", "+91-98800-00003", Role.ROLE_STAFF);
        staffElec.setDepartment(elecDept);
        userRepository.save(staffElec);

        User resident = new User("resident.demo@example.com", passwordEncoder.encode("Resident#2026"), "Jane Citizen", "+91-98800-00004", Role.ROLE_RESIDENT);
        userRepository.save(resident);

        // Ensure all 4 department staff accounts (including Water & Sanitation) exist on first boot
        ensureDefaultStaffMembers();

        // 4. Sample Bengaluru Issues
        createSampleIssue(
                "ISS-2026-00101",
                "Deep crater pothole near Sony World Junction",
                "Severe asphalt crater across the right lane causing hazardous braking and vehicle wheel damage near 80 Feet Road junction.",
                catPothole,
                roadsDept,
                Priority.HIGH,
                IssueStatus.IN_PROGRESS,
                resident,
                staffRoads,
                "80 Feet Rd, 4th Block, Koramangala, Bengaluru, Karnataka 560034",
                12.935200,
                77.624500,
                14,
                LocalDateTime.now().plusHours(30)
        );

        createSampleIssue(
                "ISS-2026-00102",
                "Broken streetlight and dark stretch on 100 Feet Road",
                "Streetlight fixture hanging loosely and flickering erratically, causing complete darkness near 12th Main intersection.",
                catStreetlight,
                elecDept,
                Priority.MEDIUM,
                IssueStatus.ASSIGNED,
                resident,
                staffElec,
                "100 Feet Rd, HAL 2nd Stage, Indiranagar, Bengaluru, Karnataka 560038",
                12.971900,
                77.641200,
                5,
                LocalDateTime.now().plusHours(18)
        );

        createSampleIssue(
                "ISS-2026-00103",
                "Overflowing community garbage blackspot near Metro station",
                "Municipal bins overflowing for 3 consecutive days. Wet and dry waste spilling onto the pedestrian footpath.",
                catGarbage,
                saniDept,
                Priority.MEDIUM,
                IssueStatus.REPORTED,
                resident,
                null,
                "CMH Road, Stage 1, Indiranagar, Bengaluru, Karnataka 560038",
                12.978400,
                77.638500,
                9,
                LocalDateTime.now().plusHours(20)
        );

        createSampleIssue(
                "ISS-2026-00104",
                "Stormwater drain overflow and waterlogging on Outer Ring Road",
                "Blocked stormwater canal causing rainwater inundation across 2 lanes near Bellandur eco-space.",
                catWater,
                waterDept,
                Priority.HIGH,
                IssueStatus.REPORTED,
                resident,
                null,
                "Outer Ring Road, Bellandur, Bengaluru, Karnataka 560103",
                12.930400,
                77.678400,
                18,
                LocalDateTime.now().plusHours(16)
        );

        logger.info("Sample Bengaluru seed data initialized successfully!");
    }

    private void purgeNonBengaluruIssues() {
        List<Issue> nonBengaluruIssues = issueRepository.findAll().stream()
                .filter(iss -> iss.getLatitude() == null || iss.getLongitude() == null || !IssueService.isInsideBengaluru(iss.getLatitude(), iss.getLongitude()))
                .collect(Collectors.toList());

        if (!nonBengaluruIssues.isEmpty()) {
            logger.info("Found {} issues outside Bengaluru (e.g. US coordinates). Purging them from system...", nonBengaluruIssues.size());
            for (Issue old : nonBengaluruIssues) {
                List<Notification> notifs = notificationRepository.findByIssueId(old.getId());
                if (!notifs.isEmpty()) {
                    notificationRepository.deleteAll(notifs);
                }
                statusHistoryRepository.deleteAll(statusHistoryRepository.findByIssueIdOrderByCreatedAtAsc(old.getId()));
                attachmentRepository.deleteAll(attachmentRepository.findByIssueId(old.getId()));
                commentRepository.deleteAll(commentRepository.findByIssueIdOrderByCreatedAtAsc(old.getId()));
                List<IssueUpvote> upvotes = upvoteRepository.findAll().stream()
                        .filter(u -> u.getIssue().getId().equals(old.getId()))
                        .collect(Collectors.toList());
                upvoteRepository.deleteAll(upvotes);
                issueRepository.delete(old);
            }
            logger.info("Purged all US / non-Bengaluru issues successfully.");
        }
    }

    private void seedBengaluruIssuesFromExistingData() {
        logger.info("Seeding Bengaluru issues for existing database...");
        List<Department> departments = departmentRepository.findAll();
        List<Category> categories = categoryRepository.findAll();
        List<User> users = userRepository.findAll();

        if (departments.isEmpty() || categories.isEmpty() || users.isEmpty()) return;

        Department roadsDept = departments.stream().filter(d -> "ROADS".equals(d.getCode())).findFirst().orElse(departments.get(0));
        Department elecDept = departments.stream().filter(d -> "ELEC".equals(d.getCode())).findFirst().orElse(departments.get(0));
        Department saniDept = departments.stream().filter(d -> "SANI".equals(d.getCode())).findFirst().orElse(departments.get(0));

        Category catPothole = categories.stream().filter(c -> c.getCode().contains("POTHOLE")).findFirst().orElse(categories.get(0));
        Category catStreetlight = categories.stream().filter(c -> c.getCode().contains("LIGHT")).findFirst().orElse(categories.get(0));
        Category catGarbage = categories.stream().filter(c -> c.getCode().contains("GARBAGE")).findFirst().orElse(categories.get(0));

        User resident = users.stream().filter(u -> u.getRole() == Role.ROLE_RESIDENT).findFirst().orElse(users.get(0));
        User staffRoads = users.stream().filter(u -> u.getRole() == Role.ROLE_STAFF && u.getDepartment() != null && u.getDepartment().getId().equals(roadsDept.getId())).findFirst().orElse(null);
        User staffElec = users.stream().filter(u -> u.getRole() == Role.ROLE_STAFF && u.getDepartment() != null && u.getDepartment().getId().equals(elecDept.getId())).findFirst().orElse(null);

        createSampleIssue(
                "ISS-2026-00101",
                "Deep crater pothole near Sony World Junction",
                "Severe asphalt crater across the right lane causing hazardous braking and vehicle wheel damage near 80 Feet Road junction.",
                catPothole,
                roadsDept,
                Priority.HIGH,
                IssueStatus.IN_PROGRESS,
                resident,
                staffRoads,
                "80 Feet Rd, 4th Block, Koramangala, Bengaluru, Karnataka 560034",
                12.935200,
                77.624500,
                14,
                LocalDateTime.now().plusHours(30)
        );

        createSampleIssue(
                "ISS-2026-00102",
                "Broken streetlight and dark stretch on 100 Feet Road",
                "Streetlight fixture hanging loosely and flickering erratically, causing complete darkness near 12th Main intersection.",
                catStreetlight,
                elecDept,
                Priority.MEDIUM,
                IssueStatus.ASSIGNED,
                resident,
                staffElec,
                "100 Feet Rd, HAL 2nd Stage, Indiranagar, Bengaluru, Karnataka 560038",
                12.971900,
                77.641200,
                5,
                LocalDateTime.now().plusHours(18)
        );

        createSampleIssue(
                "ISS-2026-00103",
                "Overflowing community garbage blackspot near Metro station",
                "Municipal bins overflowing for 3 consecutive days. Wet and dry waste spilling onto the pedestrian footpath.",
                catGarbage,
                saniDept,
                Priority.MEDIUM,
                IssueStatus.REPORTED,
                resident,
                null,
                "CMH Road, Stage 1, Indiranagar, Bengaluru, Karnataka 560038",
                12.978400,
                77.638500,
                9,
                LocalDateTime.now().plusHours(20)
        );
        logger.info("Bengaluru demo issues created successfully.");
    }

    private void createSampleIssue(
            String trackingNumber,
            String title,
            String description,
            Category category,
            Department department,
            Priority priority,
            IssueStatus status,
            User resident,
            User staff,
            String address,
            Double lat,
            Double lon,
            int upvotes,
            LocalDateTime slaDeadline) {

        Issue issue = new Issue();
        issue.setTrackingNumber(trackingNumber);
        issue.setTitle(title);
        issue.setDescription(description);
        issue.setCategory(category);
        issue.setDepartment(department);
        issue.setPriority(priority);
        issue.setStatus(status);
        issue.setResident(resident);
        issue.setAssignedStaff(staff);
        issue.setAddressText(address);
        issue.setLatitude(lat);
        issue.setLongitude(lon);
        issue.setUpvoteCount(upvotes);
        issue.setSlaDeadline(slaDeadline);
        issue.setIsOverdue(false);

        Issue saved = issueRepository.save(issue);

        IssueStatusHistory history = new IssueStatusHistory(
                saved,
                null,
                status,
                resident,
                "Seeded sample issue: " + title
        );
        statusHistoryRepository.save(history);
    }

    private void ensureDefaultStaffMembers() {
        if (departmentRepository.count() == 0) return;

        departmentRepository.findByCode("ROADS").ifPresent(roadsDept -> {
            if (userRepository.findByEmail("staff.roads@citygov.org").isEmpty()) {
                User staffRoads = new User("staff.roads@citygov.org", passwordEncoder.encode("Staff#2026"), "Robert Vance (Roads Crew)", "+91-98800-00002", Role.ROLE_STAFF);
                staffRoads.setDepartment(roadsDept);
                userRepository.save(staffRoads);
                logger.info("Initialized default Roads staff member.");
            }
        });

        departmentRepository.findByCode("ELEC").ifPresent(elecDept -> {
            if (userRepository.findByEmail("staff.elec@citygov.org").isEmpty()) {
                User staffElec = new User("staff.elec@citygov.org", passwordEncoder.encode("Staff#2026"), "Sarah Connor (Elec Crew)", "+91-98800-00003", Role.ROLE_STAFF);
                staffElec.setDepartment(elecDept);
                userRepository.save(staffElec);
                logger.info("Initialized default Electrical staff member.");
            }
        });

        departmentRepository.findByCode("WATER").ifPresent(waterDept -> {
            if (userRepository.findByEmail("staff.water@citygov.org").isEmpty()) {
                User staffWater = new User("staff.water@citygov.org", passwordEncoder.encode("Staff#2026"), "Suresh Kumar (Water Works Crew)", "+91-98800-00005", Role.ROLE_STAFF);
                staffWater.setDepartment(waterDept);
                userRepository.save(staffWater);
                logger.info("Initialized default Water Works staff member.");
            }
        });

        departmentRepository.findByCode("SANI").ifPresent(saniDept -> {
            if (userRepository.findByEmail("staff.sani@citygov.org").isEmpty()) {
                User staffSani = new User("staff.sani@citygov.org", passwordEncoder.encode("Staff#2026"), "Maya Patel (Sanitation Crew)", "+91-98800-00006", Role.ROLE_STAFF);
                staffSani.setDepartment(saniDept);
                userRepository.save(staffSani);
                logger.info("Initialized default Sanitation staff member.");
            }
        });
    }
}
