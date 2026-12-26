/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/*
 * Stub of the client library of thermal-engine, which this device does not run.
 * The camera HAL loads it, and only starts its own temperature monitor if it
 * finds these functions.
 */

#include <stdint.h>
#include <thermal_client.h>

int thermal_client_register_callback(char* client_name, int (*callback)(int, void*, void*),
                                     void* data) {
    // Any positive handle means success
    return 1;
}

void thermal_client_unregister_callback(int client_cb_handle) {}

int thermal_bandwidth_client_request(char* client_name, int req_data) {
    return 0;
}

void thermal_bandwidth_client_cancel_request(char* client_name) {}
