package incident.client.incidents.data

import incident.client.core.network.ApiResult
import incident.shared.vehicles.VehicleResponse

// An interface, so ViewModels can be tested with a fake instead of the server
interface VehicleRepository {
    suspend fun getVehicle(licensePlate: String): ApiResult<VehicleResponse>
}

class DefaultVehicleRepository(private val vehicleApi: VehicleApi) : VehicleRepository {

    override suspend fun getVehicle(licensePlate: String): ApiResult<VehicleResponse> =
        vehicleApi.getVehicle(licensePlate)
}
