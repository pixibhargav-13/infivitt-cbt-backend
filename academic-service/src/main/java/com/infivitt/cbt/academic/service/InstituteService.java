package com.infivitt.cbt.academic.service;

import com.infivitt.cbt.academic.db.InstituteEntity;
import com.infivitt.cbt.academic.db.InstituteRepository;
import com.infivitt.cbt.academic.mapper.AcademicMapper;
import com.infivitt.cbt.api.academic.model.InstituteDto;
import com.infivitt.cbt.common.exception.BusinessRuleException;
import com.infivitt.cbt.common.util.Text;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InstituteService {

  private final InstituteRepository repository;

  @Transactional(readOnly = true)
  public InstituteDto get() {
    return AcademicMapper.toDto(load());
  }

  @Transactional
  public InstituteDto update(InstituteDto dto) {
    String name = Text.clean(dto.getName());
    if (name == null) throw new BusinessRuleException("School name is required.");
    InstituteEntity e = load();
    e.setName(name);
    e.setCity(Text.clean(dto.getCity()));
    e.setCode(Text.clean(dto.getCode()));
    e.setSession(Text.clean(dto.getSession()));
    e.setAddress(Text.clean(dto.getAddress()));
    e.setPhone(Text.clean(dto.getPhone()));
    e.setEmail(Text.clean(dto.getEmail()));
    e.setLogoUrl(Text.clean(dto.getLogoUrl()));
    return AcademicMapper.toDto(e);
  }

  private InstituteEntity load() {
    return repository
        .findById(InstituteEntity.SINGLETON_ID)
        .orElseThrow(() -> new IllegalStateException("Institute row missing - run the database migrations"));
  }
}
