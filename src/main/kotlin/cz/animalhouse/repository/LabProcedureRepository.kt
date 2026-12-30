package cz.animalhouse.repository

import cz.animalhouse.entity.LabProcedure
import org.springframework.data.jpa.repository.JpaRepository

interface LabProcedureRepository : JpaRepository<LabProcedure, Long>
