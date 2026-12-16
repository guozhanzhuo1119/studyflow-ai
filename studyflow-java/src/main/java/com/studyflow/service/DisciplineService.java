package com.studyflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.studyflow.common.ApiException;
import com.studyflow.dto.StructureDtos;
import com.studyflow.dto.WriteDtos;
import com.studyflow.entity.Discipline;
import com.studyflow.entity.Subject;
import com.studyflow.mapper.DisciplineMapper;
import com.studyflow.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DisciplineService {

    private final DisciplineMapper disciplineMapper;
    private final SubjectMapper subjectMapper;

    public DisciplineService(DisciplineMapper disciplineMapper, SubjectMapper subjectMapper) {
        this.disciplineMapper = disciplineMapper;
        this.subjectMapper = subjectMapper;
    }

    public List<StructureDtos.DisciplineView> list() {
        LambdaQueryWrapper<Discipline> query = new LambdaQueryWrapper<>();
        query.orderByAsc(Discipline::getOrderNum).orderByAsc(Discipline::getCreatedAt);
        List<Discipline> disciplines = disciplineMapper.selectList(query);
        List<StructureDtos.DisciplineView> views = new ArrayList<>(disciplines.size());
        for (Discipline discipline : disciplines) {
            views.add(toView(discipline));
        }
        return views;
    }

    public StructureDtos.DisciplineView get(String disciplineId) {
        Discipline discipline = disciplineMapper.selectById(disciplineId);
        if (discipline == null) {
            throw new ApiException(404, "学科不存在");
        }
        return toView(discipline);
    }

    public StructureDtos.DisciplineView create(WriteDtos.DisciplineRequest request) {
        Discipline discipline = new Discipline();
        discipline.setId("disc-" + shortId());
        discipline.setName(request.name());
        discipline.setDescription(request.description());
        discipline.setOrderNum(request.orderNum() == null ? 0 : request.orderNum());
        discipline.setCreatedAt(LocalDateTime.now());
        disciplineMapper.insert(discipline);
        return toView(discipline);
    }

    public StructureDtos.DisciplineView update(String disciplineId, WriteDtos.DisciplineRequest request) {
        Discipline discipline = disciplineMapper.selectById(disciplineId);
        if (discipline == null) {
            throw new ApiException(404, "学科不存在");
        }
        discipline.setName(request.name());
        discipline.setDescription(request.description());
        discipline.setOrderNum(request.orderNum() == null ? 0 : request.orderNum());
        disciplineMapper.updateById(discipline);
        return toView(discipline);
    }

    private StructureDtos.DisciplineView toView(Discipline discipline) {
        Long subjectCount = subjectMapper.selectCount(
                new LambdaQueryWrapper<Subject>().eq(Subject::getDisciplineId, discipline.getId()));
        return new StructureDtos.DisciplineView(
                discipline.getId(),
                discipline.getName(),
                discipline.getDescription(),
                discipline.getOrderNum(),
                subjectCount == null ? 0L : subjectCount,
                discipline.getCreatedAt());
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}
