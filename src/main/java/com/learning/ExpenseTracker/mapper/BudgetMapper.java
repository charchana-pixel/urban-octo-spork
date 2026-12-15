package com.learning.ExpenseTracker.mapper;

import com.learning.ExpenseTracker.dto.BudgetDTO;
import com.learning.ExpenseTracker.entity.MonthlyBudget;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface BudgetMapper {

    @Mapping(source = "budgetYear", target = "year")
    @Mapping(source = "budgetMonth", target = "month")
    BudgetDTO toDTO(MonthlyBudget budget);

    List<BudgetDTO> toDTOList(List<MonthlyBudget> budgets);
}
