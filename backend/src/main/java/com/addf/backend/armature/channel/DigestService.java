package com.addf.backend.armature.channel;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Makes, sends, and removes digests (SPEC-INC-09, 09d). A digest is its maker's, of a board they may read; anyone
 * else's is not found. Sending builds the notice as the owner and delivers it on each channel the digest names, or on
 * the owner's chain when it names none.
 */
@Service
public class DigestService {

    /** What a digest request holds, as written: checked by {@link #create}. */
    public record DigestRequest(String board, ScheduleRequest schedule, List<String> channels) {
    }

    public record ScheduleRequest(String every, String day, String time, String zone) {
    }

    private final DigestRepository digests;
    private final DigestBuilder builder;
    private final Notifier notifier;
    private final ChannelRouter router;
    private final BoardService boards;
    private final ActorResolver actors;
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public DigestService(DigestRepository digests, DigestBuilder builder, Notifier notifier, ChannelRouter router,
            BoardService boards, ActorResolver actors) {
        this.digests = digests;
        this.builder = builder;
        this.notifier = notifier;
        this.router = router;
        this.boards = boards;
        this.actors = actors;
    }

    /**
     * @throws InvalidRequestException naming each member that cannot be used
     * @throws ProblemException when the board cannot be read by the actor
     */
    public Digest create(Actor actor, DigestRequest request) {
        List<FieldProblem> problems = new ArrayList<>();
        if (request.board() == null || request.board().isBlank()) {
            problems.add(new FieldProblem("/board", "is required: the id of the board to send."));
        }
        Digest.Schedule schedule = schedule(request.schedule(), problems);
        List<String> channels = request.channels() == null ? List.of() : List.copyOf(request.channels());
        for (int i = 0; i < channels.size(); i++) {
            if (!router.channels().containsKey(channels.get(i))) {
                problems.add(new FieldProblem("/channels/" + i, "must be one of " + router.channels().keySet().stream()
                        .sorted().toList() + "."));
            }
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        boards.board(actor, request.board());
        Instant now = clock.instant();
        return digests.save(new Digest(UUID.randomUUID().toString(), actor.userId(), actor.organizationId(),
                request.board(), schedule, channels, now, schedule.next(now), null));
    }

    public List<Digest> digests(Actor actor) {
        return digests.findByOwner(actor.organizationId(), actor.userId());
    }

    public Digest digest(Actor actor, String id) {
        return digests.findById(id).filter(found -> found.ownerId().equals(actor.userId())
                && found.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("digest", id));
    }

    public void delete(Actor actor, String id) {
        digests.delete(digest(actor, id).id());
    }

    /** Sends one of the actor's digests now ({@code arm:send}); its schedule moves on from now. */
    public Digest sendNow(Actor actor, String id) {
        return send(actor, digest(actor, id));
    }

    /** Sends every digest that is due, each as its owner; one that fails does not stop the others. */
    public List<Digest> sendDue() {
        List<Digest> sent = new ArrayList<>();
        for (Digest due : digests.findDue(clock.instant())) {
            Optional<Actor> owner = actors.resolve(due.ownerId(), Map.of());
            if (owner.isEmpty()) {
                sent.add(digests.save(due.ran(new Digest.Run(clock.instant(),
                        "skipped: the owner can no longer sign in.", null))));
                continue;
            }
            sent.add(ActingAs.actor(owner.get(), () -> send(owner.get(), due)));
        }
        return sent;
    }

    private Digest send(Actor owner, Digest digest) {
        Notice notice;
        try {
            notice = builder.notice(owner, digest);
        } catch (ProblemException unreadable) {
            return digests.save(digest.ran(new Digest.Run(clock.instant(), "skipped: " + unreadable.detail(), null)));
        }
        Notification notification = digest.channels().isEmpty() ? notifier.notify(owner, notice)
                : notifier.notifyOn(owner, notice, digest.channels());
        String outcome = notification.deliveredOn().isEmpty() ? "sent on no channel" : "sent on "
                + String.join(", ", notification.deliveredOn());
        return digests.save(digest.ran(new Digest.Run(clock.instant(), outcome, notification.id())));
    }

    private static Digest.Schedule schedule(ScheduleRequest request, List<FieldProblem> problems) {
        if (request == null) {
            problems.add(new FieldProblem("/schedule", "is required: { every, day, time, zone }."));
            return null;
        }
        String every = request.every() == null ? Digest.Schedule.WEEK : request.every();
        if (!List.of(Digest.Schedule.WEEK, Digest.Schedule.DAY).contains(every)) {
            problems.add(new FieldProblem("/schedule/every", "must be week or day."));
        }
        DayOfWeek day = null;
        if (Digest.Schedule.WEEK.equals(every)) {
            try {
                day = DayOfWeek.valueOf(String.valueOf(request.day()).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException notADay) {
                problems.add(new FieldProblem("/schedule/day", "must be a day of the week, such as MONDAY."));
            }
        }
        LocalTime time = null;
        try {
            time = LocalTime.parse(request.time() == null ? "08:00" : request.time());
        } catch (DateTimeParseException notATime) {
            problems.add(new FieldProblem("/schedule/time", "must be a time of day such as 08:00."));
        }
        ZoneId zone = null;
        try {
            zone = ZoneId.of(request.zone() == null ? "UTC" : request.zone());
        } catch (RuntimeException notAZone) {
            problems.add(new FieldProblem("/schedule/zone", "must be a time zone such as America/New_York."));
        }
        return new Digest.Schedule(every, day, time, zone);
    }
}
