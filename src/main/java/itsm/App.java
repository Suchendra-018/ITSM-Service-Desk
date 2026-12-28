package itsm;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.persistence.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpStatus;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableJpaRepositories(considerNestedRepositories = true)
public class App {
  public static void main(String[] args) { SpringApplication.run(App.class, args); }

  public enum Role { ADMIN, EMPLOYEE, USER }

  @Entity(name = "Account") @Table(name = "accounts")
  public static class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, nullable = false) public String username;
    @JsonIgnore public String password;
    @Enumerated(EnumType.STRING) public Role role;
    public boolean enabled = true;
  }

  @Entity(name = "Ticket") @Table(name = "tickets")
  public static class Ticket {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true) public String ticketNo;
    public String type, title, category, subcategory, contactType, priority, status,
        impact, urgency, assignmentGroup, caller, createdBy, assignedTo, related;
    @Column(length = 4000) public String description;
    @Column(length = 8000) public String workNotes;
    @Column(length = 4000) public String resolution;
    public Instant createdAt;
  }

  @Entity(name = "Counter") @Table(name = "ticket_counters")
  public static class Counter { @Id public String type; public long last; }
  @Entity(name = "Reservation") @Table(name = "ticket_reservations")
  public static class Reservation { @Id public String ticketNo; public String username; }
  public interface Counters extends JpaRepository<Counter, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select c from Counter c where c.type = ?1") Counter lock(String type);
  }
  public interface Reservations extends JpaRepository<Reservation, String> {}
  public interface Accounts extends JpaRepository<Account, Long> { Optional<Account> findByUsername(String u); }
  public interface Tickets extends JpaRepository<Ticket, Long> {}

  public record Creds(String username, String password, Role role, Boolean enabled) {}
  public record Req(String type, String title, String description, String category, String subcategory,
      String contactType, String priority, String status, String impact, String urgency,
      String assignmentGroup, String caller, String assignedTo, String related, String workNote, String resolution, String ticketNo) {}

  static ResponseStatusException fail(HttpStatus s, String m) { return new ResponseStatusException(s, m); }
  static void check(boolean ok, String m) { if (!ok) throw fail(HttpStatus.BAD_REQUEST, m); }
  static void allow(boolean ok) { if (!ok) throw fail(HttpStatus.FORBIDDEN, "You do not have permission for this action"); }
  static String priorityFor(String impact, String urgency) {
    return switch (impact) {
      case "High" -> switch (urgency) {
        case "High" -> "Critical";
        case "Medium" -> "High";
        default -> "Medium";
      };
      case "Medium" -> switch (urgency) {
        case "High" -> "High";
        case "Medium" -> "Medium";
        default -> "Low";
      };
      default -> switch (urgency) {
        case "High" -> "Medium";
        default -> "Low";
      };
    };
  }

  @Configuration
  public static class Security {
    final SecretKey key;
    Security(@Value("${app.jwt-secret}") String s) {
      byte[] b = s.getBytes(StandardCharsets.UTF_8);
      if (s.isBlank()) { b = new byte[48]; new SecureRandom().nextBytes(b); }
      key = Keys.hmacShaKeyFor(b); // JWT_SECRET needs 32+ characters
    }
    @Bean BCryptPasswordEncoder encoder() { return new BCryptPasswordEncoder(); }
    String token(Account a) {
      return Jwts.builder().subject(a.username).expiration(new Date(System.currentTimeMillis() + 28_800_000)).signWith(key).compact();
    }
    @Bean SecurityFilterChain chain(HttpSecurity http, Accounts accounts) throws Exception {
      var jwt = new OncePerRequestFilter() {
        @Override protected void doFilterInternal(HttpServletRequest rq, HttpServletResponse rs, FilterChain fc) throws ServletException, IOException {
          String h = rq.getHeader("Authorization");
          if (h != null && h.startsWith("Bearer ")) try {
            String u = Jwts.parser().verifyWith(key).build().parseSignedClaims(h.substring(7)).getPayload().getSubject();
            accounts.findByUsername(u).filter(a -> a.enabled).ifPresent(a -> SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(a, null, List.of(new SimpleGrantedAuthority("ROLE_" + a.role)))));
          } catch (Exception ignored) { }
          fc.doFilter(rq, rs);
        }
      };
      return http.csrf(c -> c.disable())
          .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
          .exceptionHandling(e -> e.authenticationEntryPoint((rq, rs, x) -> rs.sendError(401, "Sign in required")))
          .authorizeHttpRequests(a -> a.requestMatchers("/", "/index.html", "/app.js", "/style.css", "/dashboard", "/incidents", "/service-requests", "/problems", "/change-requests", "/my-tickets", "/assigned", "/users", "/api/auth/**", "/error").permitAll()
              .requestMatchers("/api/users/**").hasRole("ADMIN").anyRequest().authenticated())
          .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class).build();
    }
  }

  static Account make(Accounts repo, BCryptPasswordEncoder enc, String u, String p, Role r) {
    check(u != null && u.matches("[A-Za-z0-9_.]{3,30}"), "Username: 3-30 letters, numbers, _ or .");
    check(p != null && p.length() >= 8 && p.getBytes(StandardCharsets.UTF_8).length <= 72, "Password: 8-72 characters");
    check(repo.findByUsername(u).isEmpty(), "Username already taken");
    Account a = new Account(); a.username = u; a.password = enc.encode(p); a.role = r;
    return repo.save(a);
  }

  @Bean CommandLineRunner seed(Accounts repo, BCryptPasswordEncoder enc, @Value("${app.admin-password}") String p) {
    return args -> { if (!p.isBlank() && repo.findByUsername("admin").isEmpty()) make(repo, enc, "admin", p, Role.ADMIN); };
  }

  @Bean CommandLineRunner counters(Counters repo) {
    return args -> { for (String type : List.of("INC", "REQ", "PRB", "CHG")) if (!repo.existsById(type)) {
      Counter c = new Counter(); c.type = type; c.last = 1000; repo.save(c); } };
  }

  @org.springframework.stereotype.Controller
  public static class Pages {
    @GetMapping({"/dashboard", "/incidents", "/service-requests", "/problems", "/change-requests", "/my-tickets", "/assigned", "/users"})
    public String page() { return "forward:/index.html"; }
  }

  @RestController @RequestMapping("/api")
  public static class Api {
    final Accounts accounts; final Tickets tickets; final BCryptPasswordEncoder enc; final Security sec;
    final Counters counters; final Reservations reserved;
    Api(Accounts a, Tickets t, BCryptPasswordEncoder e, Security s, Counters c, Reservations r) { accounts = a; tickets = t; enc = e; sec = s; counters = c; reserved = r; }

    // Locks the counter row, so simultaneous requests get different numbers.
    @Transactional @PostMapping("/tickets/next-number")
    public Map<String, String> nextNumber(@RequestParam String type, @AuthenticationPrincipal Account me) {
      allow(me.role != Role.EMPLOYEE);
      check(List.of("INC", "REQ", "PRB", "CHG").contains(type), "Invalid ticket type");
      Counter c = counters.lock(type);
      Reservation r = new Reservation(); r.ticketNo = type + String.format("%07d", ++c.last); r.username = me.username;
      reserved.save(r);
      return Map.of("ticketNo", r.ticketNo);
    }

    Map<String, Object> session(Account a) { return Map.of("token", sec.token(a), "username", a.username, "role", a.role); }

    @PostMapping("/auth/register") public Map<String, Object> register(@RequestBody Creds c) {
      return session(make(accounts, enc, c.username(), c.password(), Role.USER));
    }
    @PostMapping("/auth/login") public Map<String, Object> login(@RequestBody Creds c) {
      return session(accounts.findByUsername(String.valueOf(c.username()))
          .filter(a -> a.enabled && c.password() != null && enc.matches(c.password(), a.password))
          .orElseThrow(() -> fail(HttpStatus.UNAUTHORIZED, "Wrong username or password")));
    }

    @GetMapping("/users") public List<Account> users() { return accounts.findAll(); }
    @PostMapping("/users") public Account addUser(@RequestBody Creds c) {
      check(c.role() != null, "Role is required");
      return make(accounts, enc, c.username(), c.password(), c.role());
    }
    @PutMapping("/users/{id}") public Account editUser(@PathVariable Long id, @RequestBody Creds c, @AuthenticationPrincipal Account me) {
      check(!id.equals(me.id), "You cannot change your own account");
      Account a = accounts.findById(id).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "User not found"));
      if (c.role() != null) a.role = c.role();
      if (c.enabled() != null) a.enabled = c.enabled();
      return accounts.save(a);
    }

    boolean canSee(Account me, Ticket t) {
      return me.role == Role.ADMIN || (me.role == Role.EMPLOYEE ? me.username.equals(t.assignedTo) : me.username.equals(t.createdBy));
    }
    Ticket find(Long id, Account me) { // 404 for hidden tickets so ids cannot be probed
      return tickets.findById(id).filter(t -> canSee(me, t)).orElseThrow(() -> fail(HttpStatus.NOT_FOUND, "Ticket not found"));
    }
    Ticket view(Ticket t, Account me) { if (me.role == Role.USER) t.workNotes = null; return t; }

    @GetMapping("/tickets") public List<Ticket> list(@AuthenticationPrincipal Account me,
        @RequestParam(defaultValue = "") String type, @RequestParam(defaultValue = "") String status,
        @RequestParam(defaultValue = "") String priority, @RequestParam(defaultValue = "") String q,
        @RequestParam(defaultValue = "") String scope) {
      String s = q.toLowerCase();
      return tickets.findAll().stream().filter(t -> canSee(me, t))
          .filter(t -> type.isEmpty() || type.equals(t.type))
          .filter(t -> status.isEmpty() || status.equals(t.status))
          .filter(t -> priority.isEmpty() || priority.equals(t.priority))
          .filter(t -> !scope.equals("mine") || me.username.equals(t.createdBy))
          .filter(t -> !scope.equals("assigned") || me.username.equals(t.assignedTo))
          .filter(t -> s.isEmpty() || (t.ticketNo + " " + t.title + " " + t.description).toLowerCase().contains(s))
          .map(t -> view(t, me)).toList();
    }
    @GetMapping("/tickets/{id}") public Ticket one(@PathVariable Long id, @AuthenticationPrincipal Account me) { return view(find(id, me), me); }

    @Transactional @PostMapping("/tickets") public Ticket create(@RequestBody Req r, @AuthenticationPrincipal Account me) {
      allow(me.role != Role.EMPLOYEE);
      check(r.type() != null && List.of("INC", "REQ", "PRB", "CHG").contains(r.type()), "Type must be INC, REQ, PRB or CHG");
      check(r.title() != null && !r.title().isBlank(), "Short description is required");
      if (me.role == Role.USER) allow(r.assignedTo() == null && r.status() == null && r.workNote() == null
          && r.resolution() == null && r.related() == null && r.assignmentGroup() == null);
      var res = reserved.findById(String.valueOf(r.ticketNo()))
          .filter(x -> x.username.equals(me.username) && x.ticketNo.startsWith(r.type()));
      check(res.isPresent(), "Ticket number is missing or already used. Open the New form again.");
      Ticket t = new Ticket();
      t.ticketNo = r.ticketNo();
      t.type = r.type(); t.status = "Open"; t.priority = "Medium"; t.createdBy = me.username; t.caller = me.username; t.createdAt = Instant.now();
      apply(t, r, me);
      reserved.delete(res.get());
      return view(tickets.save(t), me);
    }

    @PutMapping("/tickets/{id}") public Ticket update(@PathVariable Long id, @RequestBody Req r, @AuthenticationPrincipal Account me) {
      Ticket t = find(id, me);
      if (me.role != Role.ADMIN) allow(!"Closed".equals(t.status));
      if (me.role == Role.EMPLOYEE) allow(Arrays.asList(r.title(), r.description(), r.category(), r.subcategory(), r.contactType(),
          r.priority(), r.impact(), r.urgency(), r.assignmentGroup(), r.caller(), r.assignedTo()).stream().allMatch(Objects::isNull));
      if (me.role == Role.USER) allow("Open".equals(t.status) && Arrays.asList(r.status(), r.assignmentGroup(), r.assignedTo(),
          r.related(), r.workNote(), r.resolution()).stream().allMatch(Objects::isNull));
      apply(t, r, me);
      return view(tickets.save(t), me);
    }

    String text(String v, String old, int max) {
      if (v == null) return old;
      check(v.length() <= max, "Text is too long (limit " + max + ")");
      return v;
    }
    String pick(String v, String old, String... options) {
      if (v == null || v.isEmpty()) return old;
      check(List.of(options).contains(v), "Invalid value: " + v);
      return v;
    }
    void apply(Ticket t, Req r, Account me) {
      check(r.title() == null || !r.title().isBlank(), "Short description is required");
      t.title = text(r.title(), t.title, 150); t.description = text(r.description(), t.description, 4000);
      t.category = text(r.category(), t.category, 60); t.subcategory = text(r.subcategory(), t.subcategory, 60);
      t.contactType = text(r.contactType(), t.contactType, 30); t.caller = text(r.caller(), t.caller, 60);
      t.assignmentGroup = text(r.assignmentGroup(), t.assignmentGroup, 60);
      t.related = text(r.related(), t.related, 250); t.resolution = text(r.resolution(), t.resolution, 4000);
      t.status = pick(r.status(), t.status, "Open", "In Progress", "Resolved", "Closed");
      String impact = pick(r.impact(), t.impact, "Low", "Medium", "High");
      String urgency = pick(r.urgency(), t.urgency, "Low", "Medium", "High");
      String priority = pick(r.priority(), t.priority, "Low", "Medium", "High", "Critical");
      boolean riskChanged = !Objects.equals(t.impact, impact) || !Objects.equals(t.urgency, urgency);
      if ((r.priority() == null || r.priority().isEmpty()) && riskChanged && impact != null && urgency != null)
        priority = priorityFor(impact, urgency);
      t.priority = priority;
      t.impact = impact;
      t.urgency = urgency;
      if (r.assignedTo() != null) {
        if (r.assignedTo().isEmpty()) t.assignedTo = null;
        else {
          check(accounts.findByUsername(r.assignedTo()).filter(a -> a.enabled && a.role == Role.EMPLOYEE).isPresent(), "Assign to an active employee");
          t.assignedTo = r.assignedTo();
        }
      }
      if (r.workNote() != null && !r.workNote().isBlank())
        t.workNotes = text(Instant.now() + " " + me.username + ": " + r.workNote() + "\n" + Objects.toString(t.workNotes, ""), t.workNotes, 8000);
    }

    @PostMapping("/tickets/{id}/resolve") public Ticket resolve(@PathVariable Long id, @RequestBody Req r, @AuthenticationPrincipal Account me) {
      allow(me.role != Role.USER);
      Ticket t = find(id, me);
      allow(!"Closed".equals(t.status));
      check(r.resolution() != null && !r.resolution().isBlank(), "Add resolution notes first");
      t.resolution = text(r.resolution(), null, 4000); t.status = "Resolved";
      return tickets.save(t);
    }

    @DeleteMapping("/tickets/{id}") public void delete(@PathVariable Long id, @AuthenticationPrincipal Account me) {
      allow(me.role == Role.ADMIN);
      tickets.delete(find(id, me));
    }
  }
}
