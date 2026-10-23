package incident.android.data.repository

import incident.android.data.api.VehicleApi
import incident.android.data.model.ApiResult
import incident.shared.vehicles.VehicleResponse

// An interface, so ViewModels can be tested with a fake instead of the server
interface VehicleRepository {
    suspend fun getVehicle(licensePlate: String): ApiResult<VehicleResponse>
}

class DefaultVehicleRepository(private val vehicleApi: VehicleApi) : VehicleRepository {

    override suspend fun getVehicle(licensePlate: String): ApiResult<VehicleResponse> =
        vehicleApi.getVehicle(licensePlate)
}
