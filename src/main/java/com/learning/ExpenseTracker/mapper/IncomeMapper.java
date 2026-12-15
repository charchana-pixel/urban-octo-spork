package com.learning.ExpenseTracker.mapper;

import com.learning.ExpenseTracker.dto.IncomeDTO;
import com.learning.ExpenseTracker.entity.Income;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface IncomeMapper {

    IncomeDTO toDTO(Income income);

    @Mapping(target = "user", ignore = true)
    Income toEntity(IncomeDTO incomeDTO);

    List<IncomeDTO> toDTOList(List<Income> incomes);
}
