package com.infivitt.cbt.config;

import com.infivitt.cbt.academic.db.BoardRepository;
import com.infivitt.cbt.academic.service.BoardService;
import com.infivitt.cbt.academic.service.ClassService;
import com.infivitt.cbt.academic.service.InstituteService;
import com.infivitt.cbt.academic.service.StudentService;
import com.infivitt.cbt.academic.service.SubjectService;
import com.infivitt.cbt.academic.service.TeacherService;
import com.infivitt.cbt.api.academic.model.BoardRequest;
import com.infivitt.cbt.api.academic.model.ChapterDto;
import com.infivitt.cbt.api.academic.model.ClassRequest;
import com.infivitt.cbt.api.academic.model.ClassResponse;
import com.infivitt.cbt.api.academic.model.ClassSectionRef;
import com.infivitt.cbt.api.academic.model.InstituteDto;
import com.infivitt.cbt.api.academic.model.StudentRequest;
import com.infivitt.cbt.api.academic.model.SubjectRequest;
import com.infivitt.cbt.api.academic.model.SubjectResponse;
import com.infivitt.cbt.api.academic.model.TeacherCreatedResponse;
import com.infivitt.cbt.api.academic.model.TeacherRequest;
import com.infivitt.cbt.api.assessment.model.TestRequest;
import com.infivitt.cbt.api.assessment.model.TestSectionDto;
import com.infivitt.cbt.api.assessment.model.TestSettings;
import com.infivitt.cbt.api.assessment.model.TestType;
import com.infivitt.cbt.api.questionbank.model.Bloom;
import com.infivitt.cbt.api.questionbank.model.Difficulty;
import com.infivitt.cbt.api.questionbank.model.MatchPair;
import com.infivitt.cbt.api.questionbank.model.NumericAnswer;
import com.infivitt.cbt.api.questionbank.model.QuestionOption;
import com.infivitt.cbt.api.questionbank.model.QuestionRequest;
import com.infivitt.cbt.api.questionbank.model.QuestionType;
import com.infivitt.cbt.assessment.service.TestService;
import com.infivitt.cbt.questionbank.service.QuestionService;
import com.infivitt.cbt.usermanagement.db.AppUserEntity;
import com.infivitt.cbt.usermanagement.db.AppUserRepository;
import com.infivitt.cbt.usermanagement.db.UserRole;
import com.infivitt.cbt.usermanagement.security.AuthenticatedUser;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Sample school for demos and frontend development ({@code DEMO_DATA=true}). Runs only on a database
 * with no boards, and goes through the real services so every rule is applied. All demo accounts use
 * the password {@value #PASSWORD}.
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataRunner implements ApplicationRunner {

  static final String PASSWORD = "Demo@1234";

  private final BoardRepository boardRepository;
  private final AppUserRepository users;
  private final InstituteService institute;
  private final BoardService boards;
  private final ClassService classes;
  private final SubjectService subjects;
  private final TeacherService teachers;
  private final StudentService students;
  private final QuestionService questions;
  private final TestService tests;
  private final Clock clock;

  @Override
  public void run(ApplicationArguments args) {
    if (boardRepository.count() > 0) return;
    try {
      seed();
      log.warn("Demo data created. Every demo account uses the password {}", PASSWORD);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private void seed() {
    AppUserEntity admin = users.findAll().stream().filter(u -> u.getRole() == UserRole.ADMIN).findFirst().orElseThrow();
    admin.setMustChangePassword(false);
    users.save(admin);
    actAs(new AuthenticatedUser(admin.getId(), admin.getEmail(), admin.getFullName(), UserRole.ADMIN, null, null));

    institute.update(new InstituteDto().name("Sunrise International School").city("Ahmedabad, Gujarat")
        .code("SIS-AMD-0421").session("2026-27"));

    Long cbse = boards.create(new BoardRequest().name("Central Board of Secondary Education").code("CBSE")
        .description("NCERT curriculum, national board").medium("English").color("#0047BA")).getId();
    boards.create(new BoardRequest().name("Council for the Indian School Certificate Examinations").code("ICSE")
        .description("CISCE curriculum").medium("English").color("#009FD9"));

    ClassResponse c10 = classes.create(new ClassRequest().boardId(cbse).name("Class 10").sections(List.of("A", "B")).semesters(2));
    classes.create(new ClassRequest().boardId(cbse).name("Class 9").sections(List.of("A")).semesters(2));

    SubjectResponse math = subjects.create(new SubjectRequest().classId(c10.getId()).name("Mathematics").code("041").color("#0047BA")
        .chapters(List.of(
            chapter("Real Numbers", "HCF & LCM", "Irrational numbers"),
            chapter("Polynomials", "Zeroes of a polynomial"),
            chapter("Quadratic Equations", "Quadratic formula", "Nature of roots"))));
    SubjectResponse sci = subjects.create(new SubjectRequest().classId(c10.getId()).name("Science").code("086").color("#0B8A5E")
        .chapters(List.of(chapter("Chemical Reactions and Equations", "Balancing equations"), chapter("Light - Reflection and Refraction", "Mirror formula"))));

    TeacherCreatedResponse anita = teachers.create(new TeacherRequest().name("Anita Sharma").email("anita.sharma@sunrise.edu.in")
        .phone("98250 11111").qualification("M.Sc., B.Ed. (Mathematics)").subjectIds(List.of(math.getId()))
        .classTeacherOf(new ClassSectionRef().classId(c10.getId()).section("A")).password(PASSWORD));
    TeacherCreatedResponse rahul = teachers.create(new TeacherRequest().name("Rahul Mehta").email("rahul.mehta@sunrise.edu.in")
        .phone("98250 22222").qualification("M.Sc., B.Ed. (Physics)").subjectIds(List.of(sci.getId())).password(PASSWORD));
    demoReady(anita.getTeacher().getUserId());
    demoReady(rahul.getTeacher().getUserId());

    String[] names = {"Aarav Patel", "Diya Shah", "Vivaan Desai", "Ananya Joshi", "Kabir Trivedi", "Ishita Rao",
        "Arjun Nair", "Meera Iyer", "Reyansh Gupta", "Saanvi Kapoor", "Aditya Verma", "Kiara Bhatt"};
    for (int i = 0; i < names.length; i++) {
      String section = i < 8 ? "A" : "B";
      String email = names[i].toLowerCase().replace(' ', '.') + "@student.sunrise.edu.in";
      var created = students.create(new StudentRequest().name(names[i]).rollNo(String.format("%02d", i % 8 + 1))
          .classId(c10.getId()).section(section).email(email).guardian("Parent of " + names[i].split(" ")[0])
          .phone("90000 0" + String.format("%04d", i)).password(PASSWORD));
      demoReady(created.getStudent().getUserId());
    }

    // Questions are written by the subject teachers.
    actAs(new AuthenticatedUser(anita.getTeacher().getUserId(), anita.getTeacher().getEmail(), anita.getTeacher().getName(),
        UserRole.TEACHER, anita.getTeacher().getId(), null));
    Long realNumbers = math.getChapters().get(0).getId();
    Long polynomials = math.getChapters().get(1).getId();
    Long quadratics = math.getChapters().get(2).getId();
    List<Long> mathQ = new ArrayList<>();
    mathQ.add(q(math.getId(), realNumbers, QuestionType.MCQ, "The HCF of 96 and 404 is", 1, 0.25)
        .options(opts("2", "4", "8", "12")).correct(List.of("b")).explanation("96 = 2^5 x 3, 404 = 2^2 x 101, so HCF = 4.")
        .topic("HCF & LCM").let(questions::create).getId());
    mathQ.add(q(math.getId(), realNumbers, QuestionType.MSQ, "Which of these numbers are irrational?", 2, 0.5)
        .options(opts("sqrt(2)", "22/7", "pi", "0.25")).correct(List.of("a", "c")).topic("Irrational numbers")
        .let(questions::create).getId());
    mathQ.add(q(math.getId(), realNumbers, QuestionType.TRUE_FALSE, "Every composite number can be written as a product of primes.", 1, 0)
        .options(List.of(new QuestionOption().id("t").text("True"), new QuestionOption().id("f").text("False")))
        .correct(List.of("t")).let(questions::create).getId());
    mathQ.add(q(math.getId(), polynomials, QuestionType.FILL_BLANK, "A polynomial of degree 2 is called a ______ polynomial.", 1, 0)
        .answerText("quadratic|quadratic polynomial").let(questions::create).getId());
    mathQ.add(q(math.getId(), polynomials, QuestionType.NUMERIC, "If one zero of x^2 - 5x + k is 2, find k.", 2, 0)
        .numeric(new NumericAnswer().value(6.0).tolerance(0.0)).explanation("4 - 10 + k = 0, so k = 6.")
        .let(questions::create).getId());
    mathQ.add(q(math.getId(), quadratics, QuestionType.MATCH, "Match each equation with the nature of its roots.", 3, 0)
        .pairs(List.of(new MatchPair().left("x^2 - 4x + 4 = 0").right("Two equal real roots"),
            new MatchPair().left("x^2 + 1 = 0").right("No real roots"),
            new MatchPair().left("x^2 - 5x + 6 = 0").right("Two distinct real roots")))
        .let(questions::create).getId());
    mathQ.add(q(math.getId(), quadratics, QuestionType.ASSERTION,
        "Assertion (A): x^2 + 4x + 5 = 0 has no real roots.", 1, 0.25)
        .reason("Reason (R): A quadratic has no real roots when its discriminant is negative.")
        .options(opts("Both A and R are true and R explains A", "Both A and R are true but R does not explain A",
            "A is true but R is false", "A is false but R is true"))
        .correct(List.of("a")).let(questions::create).getId());
    mathQ.add(q(math.getId(), quadratics, QuestionType.SHORT, "Solve 2x^2 - 7x + 3 = 0 by factorisation.", 3, 0)
        .answerText("2x^2 - 6x - x + 3 = (2x - 1)(x - 3) = 0, so x = 1/2 or x = 3.").let(questions::create).getId());

    actAs(new AuthenticatedUser(rahul.getTeacher().getUserId(), rahul.getTeacher().getEmail(), rahul.getTeacher().getName(),
        UserRole.TEACHER, rahul.getTeacher().getId(), null));
    Long reactions = sci.getChapters().get(0).getId();
    Long light = sci.getChapters().get(1).getId();
    List<Long> sciQ = new ArrayList<>();
    sciQ.add(q(sci.getId(), reactions, QuestionType.MCQ, "Which of the following is a decomposition reaction?", 1, 0.25)
        .options(opts("CaO + H2O -> Ca(OH)2", "2H2O -> 2H2 + O2", "Zn + CuSO4 -> ZnSO4 + Cu", "NaOH + HCl -> NaCl + H2O"))
        .correct(List.of("b")).let(questions::create).getId());
    sciQ.add(q(sci.getId(), light, QuestionType.NUMERIC, "A concave mirror has focal length 15 cm. What is its radius of curvature in cm?", 2, 0)
        .numeric(new NumericAnswer().value(30.0).tolerance(0.0)).let(questions::create).getId());
    sciQ.add(q(sci.getId(), reactions, QuestionType.LONG, "Explain why respiration is an exothermic reaction, with an equation.", 5, 0)
        .answerText("Glucose is oxidised to CO2 and water, releasing energy: C6H12O6 + 6O2 -> 6CO2 + 6H2O + energy.")
        .let(questions::create).getId());

    // Tests: one live now, one next week (admin authors the combined paper).
    actAs(new AuthenticatedUser(admin.getId(), admin.getEmail(), admin.getFullName(), UserRole.ADMIN, null, null));
    OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC).truncatedTo(ChronoUnit.MINUTES);
    tests.create(test("Unit Test 1 - Real Numbers & Quadratics", TestType.UNIT_TEST, c10.getId(), now.minusHours(1), now.plusDays(2), 45)
        .sections(List.of(new TestSectionDto().title("Mathematics").subjectId(math.getId()).questionIds(mathQ)))
        .publish(true));
    tests.create(test("Mid Semester - Mathematics & Science", TestType.MID_SEMESTER, c10.getId(), now.plusDays(7), now.plusDays(7).plusHours(3), 90)
        .sections(List.of(
            new TestSectionDto().title("Section A - Mathematics").subjectId(math.getId()).questionIds(mathQ),
            new TestSectionDto().title("Section B - Science").subjectId(sci.getId()).questionIds(sciQ)))
        .publish(true));
    tests.create(test("Practice - Light", TestType.PRACTICE, c10.getId(), now.plusDays(1), now.plusDays(3), 20)
        .sections(List.of(new TestSectionDto().title("Science").subjectId(sci.getId()).questionIds(sciQ.subList(1, 2)))));
  }

  private void demoReady(Long userId) {
    users.findById(userId).ifPresent(u -> {
      u.setMustChangePassword(false);
      users.save(u);
    });
  }

  private static void actAs(AuthenticatedUser user) {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
        user, null, List.of(new SimpleGrantedAuthority(user.role().authority()))));
  }

  private static ChapterDto chapter(String name, String... topics) {
    return new ChapterDto().name(name).topics(List.of(topics));
  }

  private static List<QuestionOption> opts(String... texts) {
    List<QuestionOption> out = new ArrayList<>();
    for (int i = 0; i < texts.length; i++) out.add(new QuestionOption().id(String.valueOf((char) ('a' + i))).text(texts[i]));
    return out;
  }

  private static Q q(Long subjectId, Long chapterId, QuestionType type, String text, double marks, double negative) {
    Q q = new Q();
    q.subjectId(subjectId).chapterId(chapterId).type(type).text(text).marks(marks).negative(negative)
        .difficulty(marks >= 3 ? Difficulty.HARD : marks >= 2 ? Difficulty.MEDIUM : Difficulty.EASY)
        .bloom(Bloom.UNDERSTAND).tags(List.of("demo"));
    return q;
  }

  private static TestRequest test(String title, TestType type, Long classId, OffsetDateTime start, OffsetDateTime end, int minutes) {
    return new TestRequest().title(title).type(type).classId(classId).sectionsFor(List.of("A", "B")).semester(1)
        .durationMin(minutes).startAt(start).endAt(end)
        .instructions("Read every question carefully. Negative marking applies where shown.")
        .settings(new TestSettings().shuffleQuestions(false).shuffleOptions(true).negativeMarking(true).showResult(true)
            .allowSolutions(true).fullscreen(true).tabSwitchLimit(3).calculator(false));
  }

  /** QuestionRequest with a fluent "let" so the seed reads top to bottom. */
  private static final class Q extends QuestionRequest {
    <R> R let(java.util.function.Function<QuestionRequest, R> f) {
      return f.apply(this);
    }

    @Override
    public Q options(List<QuestionOption> o) {
      super.options(o);
      return this;
    }

    @Override
    public Q correct(List<String> c) {
      super.correct(c);
      return this;
    }

    @Override
    public Q explanation(String e) {
      super.explanation(e);
      return this;
    }

    @Override
    public Q topic(String t) {
      super.topic(t);
      return this;
    }

    @Override
    public Q answerText(String a) {
      super.answerText(a);
      return this;
    }

    @Override
    public Q numeric(NumericAnswer n) {
      super.numeric(n);
      return this;
    }

    @Override
    public Q pairs(List<MatchPair> p) {
      super.pairs(p);
      return this;
    }

    @Override
    public Q reason(String r) {
      super.reason(r);
      return this;
    }
  }
}
