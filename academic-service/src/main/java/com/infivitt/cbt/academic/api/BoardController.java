package com.infivitt.cbt.academic.api;

import com.infivitt.cbt.academic.service.BoardService;
import com.infivitt.cbt.api.academic.BoardApi;
import com.infivitt.cbt.api.academic.model.BoardRequest;
import com.infivitt.cbt.api.academic.model.BoardResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class BoardController implements BoardApi {

  private final BoardService service;

  @Override
  public ResponseEntity<List<BoardResponse>> listBoards() {
    return ResponseEntity.ok(service.list());
  }

  @Override
  public ResponseEntity<BoardResponse> getBoard(Long boardId) {
    return ResponseEntity.ok(service.get(boardId));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<BoardResponse> createBoard(BoardRequest body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<BoardResponse> updateBoard(Long boardId, BoardRequest body) {
    return ResponseEntity.ok(service.update(boardId, body));
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> deleteBoard(Long boardId) {
    service.delete(boardId);
    return ResponseEntity.noContent().build();
  }
}
