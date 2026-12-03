package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.user.User;

public interface SncrNumbering {

    String issue(Prescription prescription, User doctor);
}
