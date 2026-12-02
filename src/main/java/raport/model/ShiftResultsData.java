package raport.model;

import lombok.Getter;
import lombok.Setter;
import raport.dto.PersonDto;

import java.util.List;

@Getter
@Setter
public class ShiftResultsData {
    private PersonDto recipient;
    private String shiftDate;
    private List<ShiftResultRouteData> routes;
}
