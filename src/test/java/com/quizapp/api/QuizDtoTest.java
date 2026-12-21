package com.quizapp.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizapp.dao.QuizDAO;
import com.quizapp.dao.TimeDAO;
import com.quizapp.model.Quiz;
import com.quizapp.model.QuizStatus;
import com.quizapp.service.QuizService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests the JSON envelope for GET /api/quizzes. No server and no MySQL: fake DAOs give made-up data.
class QuizDtoTest {

    private static final LocalDateTime OPENS = LocalDateTime.of(2026, 12, 21, 10, 0);
    private static final LocalDateTime CLOSES = LocalDateTime.of(2026, 12, 21, 12, 0);
    private static final Quiz QUIZ = new Quiz(7, "OOP Quiz", "Java", OPENS, CLOSES, 20);

    @Test
    void copiesTheQuizFields() {
        QuizDto dto = QuizDto.from(QUIZ, QuizStatus.OPEN, true);
        assertEquals(7, dto.id());
        assertEquals("OOP Quiz", dto.title());
        assertEquals("Java", dto.topic());
        assertEquals("2026-12-21T10:00:00", dto.opensAt());
        assertEquals("2026-12-21T12:00:00", dto.closesAt());
        assertEquals(20, dto.durationMinutes());
        assertEquals("OPEN", dto.status());
        assertTrue(dto.alreadyAttempted());
    }

    @Test
    void statusWordsUsedByTheApi() {
        assertEquals("UPCOMING", QuizDto.apiStatus(QuizStatus.NOT_OPEN_YET));
        assertEquals("OPEN", QuizDto.apiStatus(QuizStatus.OPEN));
        assertEquals("CLOSED", QuizDto.apiStatus(QuizStatus.CLOSED));
    }

    @Test
    void jsonHasSnakeCaseNamesAndNoQuestionsOrAnswers() throws Exception {
        String json = new ObjectMapper().writeValueAsString(QuizDto.from(QUIZ, QuizStatus.CLOSED, false));
        assertEquals("{\"id\":7,\"title\":\"OOP Quiz\",\"topic\":\"Java\",\"opens_at\":\"2026-12-21T10:00:00\","
                + "\"closes_at\":\"2026-12-21T12:00:00\",\"duration_minutes\":20,\"status\":\"CLOSED\",\"alreadyAttempted\":false}", json);
        assertFalse(json.contains("question"));
        assertFalse(json.contains("correct"));
    }

    @Test
    void quizListUsesTheServerClockForEveryStatus() throws Exception {
        Quiz later = new Quiz(8, "Later", "SQL", CLOSES, CLOSES.plusHours(1), 30);
        Quiz old = new Quiz(9, "Old", "SQL", OPENS.minusDays(2), OPENS.minusDays(1), 30);
        QuizService service = serviceWith(List.of(QUIZ, later, old), OPENS.plusMinutes(30));   // server says 10:30

        List<QuizDto> list = ApiServerMain.quizList(service, Set.of(8));   // quiz 8 already submitted

        assertEquals(3, list.size());
        assertEquals("OPEN", list.get(0).status());
        assertEquals("UPCOMING", list.get(1).status());
        assertEquals("CLOSED", list.get(2).status());
        assertFalse(list.get(0).alreadyAttempted());
        assertTrue(list.get(1).alreadyAttempted());
    }

    // A real QuizService with fake "clerks": the quiz list and the server time are made up here.
    private static QuizService serviceWith(List<Quiz> quizzes, LocalDateTime serverNow) {
        QuizDAO quizDAO = new QuizDAO() {
            @Override
            public List<Quiz> findAll() {
                return quizzes;
            }
        };
        TimeDAO timeDAO = new TimeDAO() {
            @Override
            public LocalDateTime now() {
                return serverNow;
            }
        };
        return new QuizService(null, quizDAO, null, null, timeDAO);   // the other DAOs aren't needed here
    }
}
