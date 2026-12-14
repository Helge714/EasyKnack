# C++ Block example

Install the ZIP via the plugin settings in EasyKnack. The archive root
contains `plugin.properties`, `java/` and `native/`. Add **C++ Block**
from Routing and connect an audio signal. The example halves the amplitude.

Edit `native/CppBlockExample.hpp` in the installed plugin sources and rebuild
with the plugin tools. The Java definition describes the graph ports.
The C++ processor receives the host's `ProcessContext` directly. The host
supplies the input and output buffers for the current channel. Process
exactly `context.bufferSize` samples, which is the number of frames in
this call. Buffers belong to the host and are valid during the call.
Allocate working storage during setup and keep the processing callback
free of blocking operations. Plugin updates follow the normal plugin
activation workflow, which can require a restart.
