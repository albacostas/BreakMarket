package com.albadiego.breakmarket.config;

import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetOrder;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.Person;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.CoupleRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.PersonRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.utils.enums.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Datos de demostración (solo si la BD está vacía: sin apuestas).
 * Para regenerar la demo: {@code docker compose down -v && docker compose up -d --build}
 *
 * Usuarios y su contenido (cartera de cada uno):
 * - devadmin (ADMIN, sub "development|admin": es QUIEN ERES al entrar con
 *   SPRING_PROFILES_ACTIVE=development): 2 apuestas activas, 1 ganada, 1 perdida,
 *   1 pedido pendiente y 1 pedido ejecutado.
 * - tester: 1 activa + 1 ganada.
 * - lucia_fan: 1 activa + 1 ganada.
 * - salseo_queen: 1 activa + 1 perdida + 1 pedido pendiente.
 * - corazon_roto: 1 activa + 1 perdida.
 */
@Component
@Order(1)
//@Profile("development")
public class SeedInitialData implements CommandLineRunner {

    private final BetRepository betRepository;
    private final BetOptionRepository betOptionRepository;
    private final BetTicketRepository betTicketRepository;
    private final BetOrderRepository betOrderRepository;
    private final EvidenceRepository evidenceRepository;
    private final UserRepository userRepository;
    private final CoupleRepository coupleRepository;
    private final PersonRepository personRepository;

    public SeedInitialData(
            BetRepository betRepository,
            BetOptionRepository betOptionRepository,
            BetTicketRepository betTicketRepository,
            BetOrderRepository betOrderRepository,
            EvidenceRepository evidenceRepository,
            UserRepository userRepository,
            CoupleRepository coupleRepository,
            PersonRepository personRepository) {
        this.betRepository = betRepository;
        this.betOptionRepository = betOptionRepository;
        this.betTicketRepository = betTicketRepository;
        this.betOrderRepository = betOrderRepository;
        this.evidenceRepository = evidenceRepository;
        this.userRepository = userRepository;
        this.coupleRepository = coupleRepository;
        this.personRepository = personRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User admin = user("admin", "Administrador", "admin@breakmarket.com", 1000, UserRole.ADMIN, "1");
        User devadmin = user("devadmin", "Dev Admin", "dev@breakmarket.com", 1500, UserRole.ADMIN, "development|admin");
        User tester = user("tester", "Usuario de pruebas", "tester@breakmarket.com", 1000, UserRole.USER, "2");
        User luciaFan = user("lucia_fan", "Lucía Fan", "lucia.fan@breakmarket.com", 2450, UserRole.USER, "3");
        User salseoQueen = user("salseo_queen", "Reina del Salseo", "salseo.queen@breakmarket.com", 1800, UserRole.USER, "4");
        User corazonRoto = user("corazon_roto", "Corazón Roto", "corazon.roto@breakmarket.com", 320, UserRole.USER, "5");

        if (betRepository.count() > 0) {
            return;
        }

        Person ana = person("Ana García");
        Person luis = person("Luis Pérez");
        Person marta = person("Marta López");
        Person diego = person("Diego Ruiz");
        Person sara = person("Sara Gil");
        Person hugo = person("Hugo Méndez");
        Person lucia = person("Lucía Fernández");
        Person pablo = person("Pablo Torres");
        Person martin = person("Martín Castro");
        Person izan = person("Izan Monterroso");
        Person salvia = person("Salvia Sisa");
        Person isma = person("Isma Rodríguez");

        Couple anaLuis = couple(ana, luis, CoupleState.RELATIONSHIP);
        Couple martaDiego = couple(marta, diego, CoupleState.HOOKING_UP);
        Couple saraHugo = couple(sara, hugo, CoupleState.RELATIONSHIP);
        Couple luciaPablo = couple(lucia, pablo, CoupleState.BREAK_UP);
        Couple martinIzan = couple(martin, izan, CoupleState.HOOKING_UP);
        Couple salviaIsma = couple(salvia, isma, CoupleState.RELATIONSHIP);

        // 1. YES_NO abierta (Ana & Luis)
        Bet b1 = bet(admin, anaLuis, BetType.YES_NO, "¿Seguirán Ana y Luis juntos al finalizar el año?",
                BetState.ACTIVE, Instant.now().minus(6, ChronoUnit.DAYS), Instant.now().plus(30, ChronoUnit.DAYS));
        BetOption b1si = option(b1, "Sí", 130);
        BetOption b1no = option(b1, "No", 70);
        rateAll(List.of(b1si, b1no));
        ticket(tester, b1, b1si, 1.54f, 10, TicketState.PENDING, daysAgo(2), null);
        ticket(luciaFan, b1, b1no, 2.86f, 40, TicketState.PENDING, daysAgo(5), null);
        ticket(devadmin, b1, b1si, 1.54f, 12, TicketState.PENDING, daysAgo(1), null);
        evidence(b1, b1no, tester, null, "Los vi discutiendo a gritos en la plaza. Esto pinta a ruptura.",
                daysAgo(1), null, EvidenceState.PENDING);
        evidence(b1, b1no, corazonRoto, null, "Dejó de seguir a Luis anoche sobre las 00:12. Captura disponible.",
                hoursAgo(2), null, EvidenceState.PENDING);
        order(salseoQueen, b1, b1si, new BigDecimal("1.40"), 10, BetOrderType.BUY_LOWER, BetOrderStatus.PENDING, null, null);

        // 2. PERSON abierta (Marta & Diego)
        Bet b2 = bet(admin, martaDiego, BetType.PERSON, "¿Quién es el tercero en discordia de Marta y Diego?",
                BetState.ACTIVE, Instant.now().minus(4, ChronoUnit.DAYS), Instant.now().plus(21, ChronoUnit.DAYS));
        BetOption b2ex = option(b2, "Su ex", 90);
        BetOption b2mate = option(b2, "Compañero de trabajo", 50);
        BetOption b2vecino = option(b2, "Vecino del 5º", 20);
        rateAll(List.of(b2ex, b2mate, b2vecino));
        ticket(salseoQueen, b2, b2ex, 1.78f, 25, TicketState.PENDING, daysAgo(1), null);
        ticket(devadmin, b2, b2ex, 1.78f, 30, TicketState.PENDING, hoursAgo(5), null);
        BetTicket executedTicket = ticket(devadmin, b2, b2vecino, 8.00f, 12, TicketState.PENDING, hoursAgo(2), null);
        order(devadmin, b2, b2vecino, new BigDecimal("7.50"), 12, BetOrderType.BUY_HIGHER, BetOrderStatus.COMPLETED, daysAgo(1), executedTicket);
        evidence(b2, b2mate, luciaFan, admin, "Dicen que es el compañero, pero sin fotos no me lo creo.",
                daysAgo(4), daysAgo(3), EvidenceState.NOT_ACCEPTED);
        evidence(b2, b2ex, tester, null, "El ex merodeando por su calle tres noches seguidas. Ojo.",
                daysAgo(2), null, EvidenceState.PENDING);

        // 3. DATE abierta (Sara & Hugo)
        Bet b3 = bet(admin, saraHugo, BetType.DATE, "¿Cuándo anunciarán Sara y Hugo su ruptura?",
                BetState.ACTIVE, Instant.now().minus(2, ChronoUnit.DAYS), Instant.now().plus(14, ChronoUnit.DAYS));
        BetOption b3semana = option(b3, "Esta semana", 40);
        BetOption b3mes = option(b3, "Este mes", 80);
        BetOption b3nunca = option(b3, "Nunca rompen", 30);
        rateAll(List.of(b3semana, b3mes, b3nunca));
        ticket(corazonRoto, b3, b3nunca, 5.00f, 5, TicketState.PENDING, hoursAgo(3), null);

        // 4. PERSON abierta (Sara & Hugo, segundo salseo)
        Bet b5 = bet(admin, saraHugo, BetType.PERSON, "¿Quién le escribe a Sara por las noches?",
                BetState.ACTIVE, Instant.now().minus(1, ChronoUnit.DAYS), Instant.now().plus(10, ChronoUnit.DAYS));
        BetOption b5ex = option(b5, "Su ex", 60);
        BetOption b5hugo = option(b5, "Hugo", 45);
        BetOption b5anon = option(b5, "Un desconocido", 15);
        rateAll(List.of(b5ex, b5hugo, b5anon));
        ticket(luciaFan, b5, b5ex, 2.00f, 20, TicketState.PENDING, hoursAgo(8), null);
        evidence(b5, b5anon, salseoQueen, null, "Número desconocido con prefijo extranjero. Huele a lío.",
                hoursAgo(6), null, EvidenceState.PENDING);

        // 5. YES_NO abierta (Martín & Izan, conocidos para la demo)
        Bet b6 = bet(admin, martinIzan, BetType.YES_NO, "¿Se liarán Martín e Izan antes de finalizar el año?",
                BetState.ACTIVE, Instant.now().minus(3, ChronoUnit.DAYS), Instant.now().plus(25, ChronoUnit.DAYS));
        BetOption b6si = option(b6, "Sí", 110);
        BetOption b6no = option(b6, "No", 60);
        rateAll(List.of(b6si, b6no));
        ticket(devadmin, b6, b6si, 1.55f, 20, TicketState.PENDING, hoursAgo(4), null);
        order(devadmin, b6, b6no, new BigDecimal("3.00"), 15, BetOrderType.BUY_HIGHER, BetOrderStatus.PENDING, null, null);
        evidence(b6, b6no, tester, null, "Izan cenando con otra persona. ¿Solo amigos? Sospechoso.",
                daysAgo(1), null, EvidenceState.PENDING);
        evidence(b6, b6si, luciaFan, null, "Se les vio comprando juntos el finde. Yo digo que siguen.",
                hoursAgo(10), null, EvidenceState.PENDING);

        // 6. YES_NO abierta (Salvia & Isma, el salseo de Ana)
        Bet b8 = bet(admin, salviaIsma, BetType.YES_NO, "¿Le pondrá Salvia los cuernos a Isma antes de fin de año?",
                BetState.ACTIVE, Instant.now().minus(2, ChronoUnit.DAYS), Instant.now().plus(18, ChronoUnit.DAYS));
        BetOption b8si = option(b8, "Sí", 95);
        BetOption b8no = option(b8, "No", 65);
        rateAll(List.of(b8si, b8no));
        ticket(salseoQueen, b8, b8si, 1.68f, 20, TicketState.PENDING, daysAgo(1), null);
        ticket(devadmin, b8, b8no, 2.46f, 8, TicketState.PENDING, hoursAgo(7), null);
        evidence(b8, b8si, salseoQueen, null, "Según Ana García, Salvia tontea con otro en el gimnasio. Ella lo vio.",
                hoursAgo(5), null, EvidenceState.PENDING);
        evidence(b8, b8no, luciaFan, null, "Isma no se entera de nada y Salvia presume de novio. Yo digo que no.",
                hoursAgo(9), null, EvidenceState.PENDING);

        // 7. YES_NO cerrada y liquidada (Lucía & Pablo)
        Bet b4 = bet(admin, luciaPablo, BetType.YES_NO, "¿Rompieron Lucía y Pablo antes del verano?",
                BetState.CLOSED, Instant.now().minus(40, ChronoUnit.DAYS), Instant.now().minus(10, ChronoUnit.DAYS));
        BetOption b4si = option(b4, "Sí", 200);
        BetOption b4no = option(b4, "No", 50);
        rateAll(List.of(b4si, b4no));
        b4si.setStatus(BetOptionStatus.WINNER);
        b4no.setStatus(BetOptionStatus.LOSER);
        betOptionRepository.save(b4si);
        betOptionRepository.save(b4no);
        ticket(tester, b4, b4si, 1.25f, 20, TicketState.REDEEMED, daysAgo(20), daysAgo(9));
        ticket(luciaFan, b4, b4si, 1.25f, 50, TicketState.REDEEMED, daysAgo(15), daysAgo(9));
        ticket(salseoQueen, b4, b4no, 5.00f, 15, TicketState.LOST, daysAgo(12), daysAgo(9));
        ticket(devadmin, b4, b4si, 1.25f, 35, TicketState.REDEEMED, daysAgo(18), daysAgo(9));
        ticket(devadmin, b4, b4no, 5.00f, 6, TicketState.LOST, daysAgo(14), daysAgo(9));
        evidence(b4, b4si, salseoQueen, admin, "Confirmado: ella misma lo anunció en directo. Se acabó.",
                daysAgo(11), daysAgo(9), EvidenceState.VALIDATED);

        // 8. DATE cerrada y liquidada (Marta & Diego, primera ruptura)
        Bet b7 = bet(admin, martaDiego, BetType.DATE, "¿Cuándo cortaron Marta y Diego la primera vez?",
                BetState.CLOSED, Instant.now().minus(60, ChronoUnit.DAYS), Instant.now().minus(20, ChronoUnit.DAYS));
        BetOption b7ene = option(b7, "En enero", 100);
        BetOption b7feb = option(b7, "En febrero", 60);
        BetOption b7siguen = option(b7, "Siguen juntos", 40);
        rateAll(List.of(b7ene, b7feb, b7siguen));
        b7ene.setStatus(BetOptionStatus.WINNER);
        b7feb.setStatus(BetOptionStatus.LOSER);
        b7siguen.setStatus(BetOptionStatus.LOSER);
        betOptionRepository.save(b7ene);
        betOptionRepository.save(b7feb);
        betOptionRepository.save(b7siguen);
        ticket(devadmin, b7, b7ene, 2.00f, 10, TicketState.REDEEMED, daysAgo(30), daysAgo(19));
        ticket(corazonRoto, b7, b7siguen, 5.00f, 8, TicketState.LOST, daysAgo(25), daysAgo(19));
        evidence(b7, b7ene, tester, admin, "Fotos de enero sin anillo. Prueba sólida.",
                daysAgo(22), daysAgo(19), EvidenceState.VALIDATED);
        evidence(b7, b7feb, corazonRoto, admin, "Yo los vi juntos en febrero, pero la foto salió movida.",
                daysAgo(21), daysAgo(19), EvidenceState.NOT_ACCEPTED);
    }

    private User user(String username, String fullName, String email, int coins, UserRole role, String sub) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User user = new User();
            user.setUsername(username);
            user.setSub(sub);
            user.setFullName(fullName);
            user.setEmail(email);
            user.setCoins(BigDecimal.valueOf(coins));
            user.setRole(role);
            return userRepository.save(user);
        });
    }

    private Person person(String fullName) {
        Person person = new Person();
        person.setFullName(fullName);
        return personRepository.save(person);
    }

    private Couple couple(Person a, Person b, CoupleState status) {
        Couple couple = new Couple();
        couple.setStatus(status);
        couple.setStartDate(Instant.now().atZone(ZoneId.of("Europe/Madrid")).toLocalDate());
        couple.setPersonA(a);
        couple.setPersonB(b);
        return coupleRepository.save(couple);
    }

    private Bet bet(User creator, Couple couple, BetType type, String description, BetState state, Instant start, Instant end) {
        Bet bet = new Bet();
        bet.setCreator(creator);
        bet.setCouple(couple);
        bet.setType(type);
        bet.setDescription(description);
        bet.setState(state);
        bet.setStartDate(start);
        bet.setEndDate(end);
        return betRepository.save(bet);
    }

    private BetOption option(Bet bet, String description, int pool) {
        BetOption option = new BetOption();
        option.setBet(bet);
        option.setDescription(description);
        option.setCurrentRate(BigDecimal.ONE);
        option.setTotalPool(BigDecimal.valueOf(pool));
        option.setStatus(BetOptionStatus.PENDING);
        return betOptionRepository.save(option);
    }

    private void rateAll(List<BetOption> options) {
        BigDecimal total = options.stream()
                .map(BetOption::getTotalPool)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        for (BetOption option : options) {
            if (option.getTotalPool().compareTo(BigDecimal.ZERO) > 0) {
                option.setCurrentRate(total.divide(option.getTotalPool(), 2, RoundingMode.HALF_UP));
            }
            betOptionRepository.save(option);
        }
    }

    private BetTicket ticket(User user, Bet bet, BetOption option, float rate, int quantity, TicketState state, Instant created, Instant resolved) {
        BetTicket ticket = new BetTicket();
        ticket.setUser(user);
        ticket.setBet(bet);
        ticket.setOption(option);
        ticket.setRate(rate);
        ticket.setQuantity(quantity);
        ticket.setState(state);
        ticket.setCreatedDate(created);
        ticket.setResolvedDate(resolved);
        return betTicketRepository.save(ticket);
    }

    private void evidence(Bet bet, BetOption option, User author, User reviewer, String comment,
                          Instant submitted, Instant reviewed, EvidenceState state) {
        Evidence evidence = new Evidence();
        evidence.setBet(bet);
        evidence.setOption(option);
        evidence.setAuthor(author);
        evidence.setReviewer(reviewer);
        evidence.setComment(comment);
        evidence.setSubmittedDate(submitted);
        evidence.setReviewedDate(reviewed);
        evidence.setState(state);
        evidenceRepository.save(evidence);
    }

    private void order(User user, Bet bet, BetOption option, BigDecimal targetRate, int quantity,
                       BetOrderType type, BetOrderStatus status, Instant resolved, BetTicket ticket) {
        BetOrder order = new BetOrder();
        order.setUser(user);
        order.setBet(bet);
        order.setOption(option);
        order.setTargetRate(targetRate);
        order.setQuantity(quantity);
        order.setOrderType(type);
        order.setCreatedDate(Instant.now());
        order.setResolvedDate(resolved);
        order.setStatus(status);
        order.setBetTicket(ticket);
        betOrderRepository.save(order);
    }

    private Instant daysAgo(int days) {
        return Instant.now().minus(days, ChronoUnit.DAYS);
    }

    private Instant hoursAgo(int hours) {
        return Instant.now().minus(hours, ChronoUnit.HOURS);
    }
}
