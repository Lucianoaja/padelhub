package com.padelhub.config;

import com.padelhub.dto.CreateMemberRequest;
import com.padelhub.dto.PaymentRequest;
import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.CourtStatus;
import com.padelhub.model.GroupClinic;
import com.padelhub.model.IndoorCourt;
import com.padelhub.model.Invoice;
import com.padelhub.model.Lesson;
import com.padelhub.model.Member;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.OutdoorCourt;
import com.padelhub.model.PaymentMethod;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.PrivateLesson;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;
import com.padelhub.model.Role;
import com.padelhub.repository.AppUserRepository;
import com.padelhub.repository.CoachRepository;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.MembershipPlanRepository;
import com.padelhub.repository.ReservationRepository;
import com.padelhub.rule.CancellationPolicy;
import com.padelhub.service.InvoiceService;
import com.padelhub.service.MemberService;
import com.padelhub.service.PricingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills the empty H2 database with invented demo data every time the app starts.
 * Plans, courts and coaches are saved through the repositories directly because they are only starting data.
 * Members, prices, invoices and payments go through the real services and rules (MemberService,
 * PricingService, InvoiceService, CancellationPolicy), so the demo data follows the same rules as the app.
 * Dates are relative to today so the demo reservations are always in the near future.
 */
@Component
public class DataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    private final AppUserRepository userRepository;
    private final MembershipPlanRepository planRepository;
    private final MemberRepository memberRepository;
    private final CoachRepository coachRepository;
    private final CourtRepository courtRepository;
    private final ReservationRepository reservationRepository;
    private final MemberService memberService;
    private final PricingService pricingService;
    private final InvoiceService invoiceService;
    private final CancellationPolicy cancellationPolicy;

    public DataLoader(AppUserRepository userRepository, MembershipPlanRepository planRepository,
                      MemberRepository memberRepository, CoachRepository coachRepository,
                      CourtRepository courtRepository, ReservationRepository reservationRepository,
                      MemberService memberService, PricingService pricingService, InvoiceService invoiceService,
                      CancellationPolicy cancellationPolicy) {
        this.userRepository = userRepository;
        this.planRepository = planRepository;
        this.memberRepository = memberRepository;
        this.coachRepository = coachRepository;
        this.courtRepository = courtRepository;
        this.reservationRepository = reservationRepository;
        this.memberService = memberService;
        this.pricingService = pricingService;
        this.invoiceService = invoiceService;
        this.cancellationPolicy = cancellationPolicy;
    }

    // One transaction: if any insert fails, nothing is saved and we never start with half the demo data
    @Override
    @Transactional
    public void run(String... args) {
        AppUser receptionist = userRepository.save(new AppUser("reception", "reception123",
                "Rosa Delgado", "reception@padelhub.test", Role.RECEPTIONIST));
        userRepository.save(new AppUser("manager", "manager123",
                "Javier Molina", "manager@padelhub.test", Role.MANAGER));
        userRepository.save(new AppUser("admin", "admin123",
                "Admin PadelHub", "admin@padelhub.test", Role.ADMIN));

        List<MembershipPlan> plans = createPlans();
        List<Court> courts = createCourts();
        List<Coach> coaches = createCoaches();
        List<Member> members = createMembers(plans, receptionist);

        createDemoReservations(members, coaches, courts, receptionist);

        log.info("Demo data loaded: {} users, {} members, {} courts, {} reservations",
                userRepository.count(), memberRepository.count(),
                courtRepository.count(), reservationRepository.count());
    }

    /** Returns Basic, Standard, Premium in that order. */
    private List<MembershipPlan> createPlans() {
        List<MembershipPlan> plans = new ArrayList<>();
        // name, monthly fee, bookings per month, days ahead, discount %
        plans.add(planRepository.save(new MembershipPlan("Basic",
                new BigDecimal("29.90"), 4, 3, new BigDecimal("0"))));
        plans.add(planRepository.save(new MembershipPlan("Standard",
                new BigDecimal("49.90"), 8, 7, new BigDecimal("5"))));
        plans.add(planRepository.save(new MembershipPlan("Premium",
                new BigDecimal("79.90"), 20, 14, new BigDecimal("10"))));
        return plans;
    }

    /** 4 indoor courts and 2 outdoor courts; the last outdoor court is under maintenance. */
    private List<Court> createCourts() {
        List<Court> courts = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            courts.add(courtRepository.save(new IndoorCourt("Indoor " + i, new BigDecimal("24.00"))));
        }
        courts.add(courtRepository.save(new OutdoorCourt("Outdoor 1", new BigDecimal("24.00"))));

        Court brokenCourt = new OutdoorCourt("Outdoor 2", new BigDecimal("24.00"));
        brokenCourt.setStatus(CourtStatus.MAINTENANCE);
        courts.add(courtRepository.save(brokenCourt));
        return courts;
    }

    private List<Coach> createCoaches() {
        AppUser coachUser1 = userRepository.save(new AppUser("coach1", "coach123",
                "Carlos Ruiz", "carlos.ruiz@padelhub.test", Role.COACH));
        AppUser coachUser2 = userRepository.save(new AppUser("coach2", "coach123",
                "Marta Vidal", "marta.vidal@padelhub.test", Role.COACH));

        List<Coach> coaches = new ArrayList<>();
        coaches.add(coachRepository.save(new Coach(coachUser1, "Advanced", new BigDecimal("30.00"))));
        coaches.add(coachRepository.save(new Coach(coachUser2, "Intermediate", new BigDecimal("25.00"))));
        return coaches;
    }

    /**
     * 6 members registered by the receptionist through MemberService, so they get MEM-0001 to MEM-0006
     * from the same code generator as real registrations. Logins are member1..member6 with password member123.
     */
    private List<Member> createMembers(List<MembershipPlan> plans, AppUser receptionist) {
        String[] names = {"Lucia Fernandez", "Pablo Navarro", "Elena Ortiz",
                "Diego Romero", "Sara Castillo", "Hugo Serrano"};
        // index into plans: 0 = Basic, 1 = Standard, 2 = Premium
        int[] planIndex = {1, 2, 0, 1, 0, 2};

        List<Member> members = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            int number = i + 1;
            CreateMemberRequest request = new CreateMemberRequest("member" + number, "member123", names[i],
                    "member" + number + "@padelhub.test", "+34 600 000 00" + number,
                    plans.get(planIndex[i]).getId());
            members.add(memberService.registerMember(request, receptionist));
        }
        return members;
    }


    /**
     * member1 gets several reservations so every feature has something to show.
     * There is also a finished, fully paid lesson last week so coach payouts have data,
     * and a lesson from yesterday whose coach still has to mark attendance.
     */
    private void createDemoReservations(List<Member> members, List<Coach> coaches,
                                        List<Court> courts, AppUser receptionist) {
        createSplitBooking(courts.get(0), members, receptionist);
        createPartlyPaidLesson(courts.get(1), members.get(0), coaches.get(0), receptionist);
        createCancelledBooking(courts.get(2), members.get(0));
        createGroupClinic(courts.get(3), members, coaches.get(1), receptionist);
        createCompletedLesson(courts.get(0), members.get(1), coaches.get(0), receptionist);
        createLessonAwaitingAttendance(courts.get(3), members.get(2), coaches.get(1), receptionist);
        createBusyWeek(members, courts, receptionist);
    }

    /**
     * One court booking of the busy week: the day (relative to today), the start time, the court (0-3 = Indoor 1-4,
     * 4 = Outdoor 1) and the players (1 = member2 ... 5 = member6). The first player is the organiser.
     */
    private record DemoBooking(int day, String time, int court, int... players) {
    }

    // A full club for the web UI's dashboard and schedule. These bookings stay away from member1, from tomorrow,
    // from Indoor 2 today and from members 5 and 6 today, so the demo stories above (and the tests) are unchanged.
    private static final List<DemoBooking> BUSY_WEEK = List.of(
            new DemoBooking(-6, "18:30", 0, 1, 2, 3, 4), new DemoBooking(-6, "20:00", 1, 5, 1),
            new DemoBooking(-5, "11:00", 1, 3, 4), new DemoBooking(-5, "18:30", 2, 1, 5, 2, 3),
            new DemoBooking(-4, "17:00", 0, 4, 2), new DemoBooking(-4, "20:00", 4, 5, 3, 1),
            new DemoBooking(-3, "09:30", 3, 2, 4), new DemoBooking(-3, "18:30", 0, 1, 2, 3, 4),
            new DemoBooking(-3, "21:30", 1, 5, 1),
            new DemoBooking(-2, "12:30", 4, 3, 5), new DemoBooking(-2, "18:30", 1, 4, 1, 2),
            new DemoBooking(-2, "20:00", 2, 5, 4, 3, 2),
            new DemoBooking(-1, "11:00", 0, 1, 5), new DemoBooking(-1, "18:30", 2, 2, 3, 4),
            new DemoBooking(-1, "20:00", 0, 5, 1, 2, 3),
            new DemoBooking(0, "09:30", 0, 1, 2), new DemoBooking(0, "11:00", 2, 3, 1, 2),
            new DemoBooking(0, "14:00", 4, 2, 3), new DemoBooking(0, "17:00", 0, 1, 2, 3),
            new DemoBooking(0, "18:30", 2, 2, 3), new DemoBooking(0, "20:00", 3, 1, 3, 2),
            new DemoBooking(2, "18:30", 2, 1, 2, 3, 4), new DemoBooking(2, "20:00", 3, 5, 4),
            new DemoBooking(3, "09:30", 0, 3, 4), new DemoBooking(3, "18:30", 1, 1, 5, 2),
            new DemoBooking(3, "20:00", 4, 4, 5),
            new DemoBooking(4, "17:00", 2, 5, 1), new DemoBooking(4, "18:30", 0, 2, 3, 4, 5),
            new DemoBooking(5, "11:00", 1, 1, 4), new DemoBooking(5, "20:00", 2, 5, 2, 3),
            new DemoBooking(6, "18:30", 0, 4, 1, 5, 2),
            new DemoBooking(7, "12:30", 3, 3, 5), new DemoBooking(7, "18:30", 1, 1, 2));

    /**
     * Court bookings made at the reception desk and priced by the real PricingService. Finished ones are
     * COMPLETED and paid by everybody; the others are CONFIRMED and only the organiser has paid so far.
     */
    private void createBusyWeek(List<Member> members, List<Court> courts, AppUser receptionist) {
        PaymentMethod[] methods = PaymentMethod.values();
        for (DemoBooking demo : BUSY_WEEK) {
            LocalDateTime start = LocalDate.now().plusDays(demo.day()).atTime(LocalTime.parse(demo.time()));
            List<Member> players = new ArrayList<>();
            for (int index : demo.players()) {
                players.add(members.get(index));
            }
            Court court = courts.get(demo.court());
            CourtBooking booking = new CourtBooking(court, start, receptionist);
            pricingService.sharePrice(booking, pricingService.calculateCourtPrice(court, start, players.get(0).getPlan()),
                    players);
            List<Invoice> charges = saveAndCharge(booking);

            boolean finished = !booking.getEndTime().isAfter(LocalDateTime.now());
            int payers = finished ? charges.size() : 1;
            for (int i = 0; i < payers; i++) {
                pay(charges.get(i), charges.get(i).getAmount(), methods[i % methods.length], receptionist);
            }
            if (finished) {
                booking.setStatus(ReservationStatus.COMPLETED);
                reservationRepository.save(booking);
            }
        }
    }

    /**
     * Tomorrow at 18:30, booked by member1 for member1-4. 24.00 + 25% peak = 30.00, minus member1's
     * 5% Standard discount = 28.50, split 7.14 + 7.12 + 7.12 + 7.12. member1 and member2 have paid their shares.
     */
    private void createSplitBooking(Court court, List<Member> members, AppUser receptionist) {
        Member member1 = members.get(0);
        CourtBooking booking = new CourtBooking(court, slot(1, 18, 30), member1.getUser());
        BigDecimal price = pricingService.calculateCourtPrice(court, booking.getStartTime(), member1.getPlan());
        pricingService.sharePrice(booking, price, members.subList(0, 4));

        List<Invoice> charges = saveAndCharge(booking);
        pay(charges.get(0), charges.get(0).getAmount(), PaymentMethod.CARD, receptionist);
        pay(charges.get(1), charges.get(1).getAmount(), PaymentMethod.CASH, receptionist);
    }

    /** Private lesson with coach1 in two days: 45.00 (30.00/hour x 1.5), member1 has paid only 20.00 so far. */
    private void createPartlyPaidLesson(Court court, Member member1, Coach coach, AppUser receptionist) {
        Lesson lesson = new PrivateLesson(court, slot(2, 11, 0), receptionist, coach);
        pricingService.sharePrice(lesson, lesson.calculatePrice(1), List.of(member1));

        Invoice charge = saveAndCharge(lesson).get(0);
        pay(charge, new BigDecimal("20.00"), PaymentMethod.CARD, receptionist);
    }

    /**
     * member1's booking tomorrow at 20:00 (28.50, priced like the split booking), cancelled late: the demo
     * pretends they cancelled 5 hours before the start, so the policy charges a 50% fee (14.25) instead.
     */
    private void createCancelledBooking(Court court, Member member1) {
        CourtBooking booking = new CourtBooking(court, slot(1, 20, 0), member1.getUser());
        BigDecimal price = pricingService.calculateCourtPrice(court, booking.getStartTime(), member1.getPlan());
        pricingService.sharePrice(booking, price, List.of(member1));
        saveAndCharge(booking);

        PlayerShare share = booking.getPlayers().get(0);
        LocalDateTime cancelledAt = booking.getStartTime().minusHours(5);
        BigDecimal fee = cancellationPolicy.cancellationFee(share.getShareAmount(), booking.getStartTime(),
                cancelledAt);
        booking.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(booking);
        invoiceService.replaceChargeWithFee(booking, share, fee, member1.getUser());
    }

    /**
     * Group clinic with coach2 in three days: 3 of 4 places taken (member1, member5, member6), nobody paid yet.
     * Each place costs 20.00 (80% of 25.00/hour), so one place is left for the join demo.
     */
    private void createGroupClinic(Court court, List<Member> members, Coach coach, AppUser receptionist) {
        GroupClinic clinic = new GroupClinic(court, slot(3, 17, 0), receptionist, coach);
        List<Member> players = List.of(members.get(0), members.get(4), members.get(5));
        pricingService.sharePrice(clinic, clinic.calculatePrice(players.size()), players);
        saveAndCharge(clinic);
    }

    /** Lesson with coach1 five days ago, fully paid by member2 and COMPLETED. */
    private void createCompletedLesson(Court court, Member member2, Coach coach, AppUser receptionist) {
        Lesson lesson = new PrivateLesson(court, slot(-5, 9, 30), receptionist, coach);
        pricingService.sharePrice(lesson, lesson.calculatePrice(1), List.of(member2));

        Invoice charge = saveAndCharge(lesson).get(0);
        pay(charge, charge.getAmount(), PaymentMethod.BANK_TRANSFER, receptionist);
        lesson.setStatus(ReservationStatus.COMPLETED);
        reservationRepository.save(lesson);
    }

    /** Private lesson with coach2 yesterday (37.50 = 25.00/hour x 1.5). coach2 has not marked attendance yet. */
    private void createLessonAwaitingAttendance(Court court, Member member3, Coach coach, AppUser receptionist) {
        Lesson lesson = new PrivateLesson(court, slot(-1, 17, 0), receptionist, coach);
        pricingService.sharePrice(lesson, lesson.calculatePrice(1), List.of(member3));
        saveAndCharge(lesson);
    }

    /** A slot start time relative to today. Slots start at 08:00, 09:30, 11:00 ... 21:30. */
    private LocalDateTime slot(int daysFromToday, int hour, int minute) {
        return LocalDate.now().plusDays(daysFromToday).atTime(LocalTime.of(hour, minute));
    }

    /** Saves the reservation and gives every player a CHARGE invoice, in the same order as the players. */
    private List<Invoice> saveAndCharge(Reservation reservation) {
        reservationRepository.save(reservation);
        return invoiceService.chargePlayers(reservation);
    }

    private void pay(Invoice invoice, BigDecimal amount, PaymentMethod method, AppUser receptionist) {
        invoiceService.recordPayment(invoice.getId(), new PaymentRequest(amount, method), receptionist);
    }
}
