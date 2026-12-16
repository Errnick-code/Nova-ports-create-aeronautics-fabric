Fabric 26.1.2 Sodium plot rendering
- Skip hidden plot geometry and bounded block entities before meshing and drawing. Rebuild dirty plots when visible again. Leave Iris passes and long-range block entity effects on the conservative path.

Fabric 26.1.2 propeller bearing rendering fix
- Render attached sails on ordinary and gyroscopic propeller bearings in the fixed world when Flywheel is active. Keep the existing moving-platform renderer and avoid drawing the same contraption twice.

Fabric 26.1.2 fixes
- Keep the Swivel Bearing plate attached to its base when a structure is assembled. Restore the joint against the actual block and wait for saved plots before reconnecting them.
- Restore moving parts on Sable platforms with the vanilla renderer and Flywheel enabled, including wooden and andesite propellers, the throttle handle and the Swivel Bearing cog.
- Restore the missing Auger Shaft and Auger Cog visuals on fixed blocks with Flywheel, and include both variants in Sodium's existing plot pass.
- Add a Fabric GameTest for a suspended Swivel Bearing: its payload must stay attached under gravity and return to the correct block on disassembly.

Additions
- Add new texture for the Gyroscopic Mechanism
- Add FE transfer capability to Docking Connectors
- Add comparator output for Typewriters when they are in use
- Add config to hide "new ponder!" tooltip
- Add custom name support for Typewriters
- Add statistics to various items
- Add a custom GUI for Steering Wheel when you're wearing goggles - *BlazerBo1*

Changes
- Update to Sable 2.0.0
- Borehead Bearings no longer break blocks with no collision shape
- Prevent fake players from using Plunger Launchers
- Adjust Optical Sensor formatting
- Remove unused block-state in Altitude Sensor
- Velocity Sensor display link readout will no longer be negative
- Reduce Optical Sensor range by 0.5 blocks
- Make Laser Pointers use the center of the entity for their hit location instead of feet location.
- Prevent Swivel Bearings from updating their target angle if they are disassembled
- Balancing changes for hot air gusts
- Propellers no longer push entities that they don't have line of sight of
- Change formatting for ExtraKinetics information to account for localization
- Scale Levitite shader based on gravity strength

Fixes
- Fix hot air physics at high pressure gradients
- Fix redstone inductor charge / discharge speed - *SeppeOngena*
- Fix for the Redstone Inductor model - *Lucky56*
- Fix ServiceLoader crash in large modpacks - *mrosnerr*
- Fix Borehead Bearings stalling when breaking certain blocks
- Fix Borehead Bearings occasionally crashing the client
- Fix Wheel Mount braking not checking redstone from correct direction
- Fix a crash with the Linked Typewriter
- Fix a crash with Springs
- Fix a crash with the Optical Sensor and waterlogged blocks
- Fix Spring shortening / lengthening issues
- Fix CC methods not properly using underlying value box numbers
- Fix airtight tooltip
- Fix client crash pertaining to Levitite catalyzing
- Fix some ExtraKinetics Issues
- Fix Propeller particles
- Fix Spring and Physics Staff rendering with Iris
- Fix packet validation for Physics Staff
- Fix performance degradation with Adjustable Burner sounds
- Fix Honey Glue recipe using `minecraft:honey` instead of `#c:honey`
- Fix Torsion Spring behavior when angle limit is lowered
- Fix Steam Burner crash on servers
- Fix Swivel Bearing constraints not being applied if plate is in world
- Fix Swivel Bearing disassembly when base and plate are on same sub-level
- Fix some special physics actors (Spring, Swivel Bearing, Rope Connector/Winch, Docking Connector) being movable on create contraptions and causing unusual behavior
- Fix Ropes not respecting tile drops gamerule
- Fix Docking Connector inventory implementation not working with new neoforge inventory changes
- Various other small bug-fixes and crash-fixes