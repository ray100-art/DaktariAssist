package com.daktariassist.clinical;

import java.util.List;

/**
 * Modified Early Obstetric Warning System (MEOWS) for pregnancy and the six weeks after birth.
 *
 * @param redTriggers    parameters in the red band
 * @param yellowTriggers parameters in the yellow band
 * @param risk           TRIGGERED when one red or two yellow parameters are present
 * @param components     per-parameter bands
 * @param missing        parameters not recorded
 */
public record ObstetricWarning(
        int redTriggers,
        int yellowTriggers,
        ObstetricRisk risk,
        String label,
        String guidance,
        List<TriggerComponent> components,
        List<String> missing
) {
}
