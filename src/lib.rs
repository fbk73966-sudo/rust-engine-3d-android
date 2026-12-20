// Rust Engine Game - tahap 1
// Viewport 3D Bevy + kamera orbit sentuh (1 jari = putar, 2 jari = zoom)

use bevy::prelude::*;

#[derive(Component)]
struct Orbit {
    yaw: f32,
    pitch: f32,
    dist: f32,
}

#[derive(Component)]
struct Spinner;

#[bevy_main]
pub fn main() {
    App::new()
        .add_plugins(DefaultPlugins.set(WindowPlugin {
            primary_window: Some(Window {
                title: "Rust Engine Game".into(),
                resizable: false,
                ..default()
            }),
            ..default()
        }))
        .insert_resource(ClearColor(Color::srgb(0.08, 0.09, 0.12)))
        .add_systems(Startup, setup)
        .add_systems(Update, (orbit_camera, spin_cube))
        .run();
}

fn setup(
    mut commands: Commands,
    mut meshes: ResMut<Assets<Mesh>>,
    mut materials: ResMut<Assets<StandardMaterial>>,
) {
    // Lantai
    commands.spawn((
        Mesh3d(meshes.add(Plane3d::default().mesh().size(20.0, 20.0))),
        MeshMaterial3d(materials.add(Color::srgb(0.25, 0.27, 0.3))),
    ));

    // Kubus (objek uji)
    commands.spawn((
        Mesh3d(meshes.add(Cuboid::new(1.0, 1.0, 1.0))),
        MeshMaterial3d(materials.add(Color::srgb(0.9, 0.4, 0.2))),
        Transform::from_xyz(0.0, 0.5, 0.0),
        Spinner,
    ));

    // Cahaya
    commands.spawn((
        DirectionalLight {
            shadows_enabled: true,
            illuminance: 8000.0,
            ..default()
        },
        Transform::from_xyz(4.0, 8.0, 4.0).looking_at(Vec3::ZERO, Vec3::Y),
    ));

    // Kamera
    commands.spawn((
        Camera3d::default(),
        Transform::from_xyz(4.0, 3.0, 6.0).looking_at(Vec3::ZERO, Vec3::Y),
        Orbit { yaw: 0.6, pitch: 0.4, dist: 8.0 },
    ));
}

fn spin_cube(time: Res<Time>, mut q: Query<&mut Transform, With<Spinner>>) {
    for mut t in &mut q {
        t.rotate_y(time.delta_secs() * 0.8);
    }
}

fn orbit_camera(
    touches: Res<Touches>,
    mut q: Query<(&mut Transform, &mut Orbit)>,
) {
    let Ok((mut t, mut o)) = q.single_mut() else {
        return;
    };

    let active: Vec<_> = touches.iter().collect();
    match active.len() {
        1 => {
            let d = active[0].delta();
            o.yaw -= d.x * 0.005;
            o.pitch = (o.pitch + d.y * 0.005).clamp(-1.4, 1.4);
        }
        2 => {
            let cur = (active[0].position() - active[1].position()).length();
            let prev = (active[0].previous_position() - active[1].previous_position()).length();
            o.dist = (o.dist - (cur - prev) * 0.02).clamp(2.0, 50.0);
        }
        _ => {}
    }

    let dir = Vec3::new(
        o.yaw.sin() * o.pitch.cos(),
        o.pitch.sin(),
        o.yaw.cos() * o.pitch.cos(),
    );
    t.translation = dir * o.dist;
    t.look_at(Vec3::ZERO, Vec3::Y);
}
