package com.anjo.spacetradersservice.repository

import com.anjo.spacetradersservice.model.AutomaticRegistration
import org.springframework.data.repository.CrudRepository

interface AutomaticRegistrationRepository : CrudRepository<AutomaticRegistration, String>
