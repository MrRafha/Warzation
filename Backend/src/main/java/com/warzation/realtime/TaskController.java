package com.warzation.realtime;

import com.warzation.application.player.Player;
import com.warzation.application.world.TaskService;
import com.warzation.application.world.WorldCommandResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Missões diárias, tarefas de início e histórico de XP (Docs/01, seção 13). */
@RestController
@RequestMapping("/api/v1/worlds/{worldId}/tasks")
public class TaskController {

    private final TaskService tasks;

    public TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    public record ClaimRequest(
            @NotBlank @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                    message = "deve ser um UUID") String commandId,
            @NotBlank String key) {
    }

    public record ExploreRequest(@NotBlank String page) {
    }

    @GetMapping
    public TaskService.TasksView view(@CurrentPlayer Player player, @PathVariable String worldId) {
        return tasks.view(player, worldId);
    }

    @PostMapping("/claim")
    public ResponseEntity<TaskService.TaskResult> claim(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody ClaimRequest request) {
        TaskService.TaskResult result = tasks.claim(player, UUID.fromString(request.commandId()), worldId,
                request.key());
        return ResponseEntity.status(result.status() == WorldCommandResult.Status.APPLIED ? HttpStatus.CREATED
                : HttpStatus.OK).body(result);
    }

    /** A tela foi vista (tarefa de início de explorar); idempotente, sem commandId. */
    @PostMapping("/explore")
    public TaskService.TasksView explore(@CurrentPlayer Player player, @PathVariable String worldId,
            @Valid @RequestBody ExploreRequest request) {
        return tasks.explore(player, worldId, request.page());
    }
}
