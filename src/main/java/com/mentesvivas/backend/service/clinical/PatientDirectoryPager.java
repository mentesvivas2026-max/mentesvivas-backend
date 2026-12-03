package com.mentesvivas.backend.service.clinical;

import com.mentesvivas.backend.dto.clinical.DoctorPatientListItem;
import com.mentesvivas.backend.dto.clinical.DoctorPatientPageResponse;
import com.mentesvivas.backend.util.Normalization;

import java.util.List;

public final class PatientDirectoryPager {

    private PatientDirectoryPager() {
    }

    public static DoctorPatientPageResponse page(List<DoctorPatientListItem> patients, String search, int page,
                                                 int size) {
        String key = Normalization.searchKey(search);
        List<DoctorPatientListItem> matching = key.isEmpty() ? patients : patients.stream()
                .filter(patient -> Normalization.searchKey(patient.name()).contains(key)).toList();
        long offset = (long) page * size;
        int from = (int) Math.min(offset, matching.size());
        int to = (int) Math.min(offset + size, matching.size());
        return new DoctorPatientPageResponse(matching.subList(from, to), page, size, matching.size());
    }
}
