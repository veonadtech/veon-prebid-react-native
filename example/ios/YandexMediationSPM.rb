require 'xcodeproj'

# Optional mediation products used by the example app only.
module YandexMediationSPM
  URL = 'https://github.com/yandexmobile/yandex-ads-sdk-mediation-ios.git'.freeze
  VERSION = '8.4.0'.freeze
  PRODUCTS = %w[
    VungleYandexMobileAdsAdapters
    MintegralYandexMobileAdsAdapters
  ].freeze

  def self.link(installer)
    installer.aggregate_targets.each do |aggregate|
      aggregate.user_targets.each do |target|
        next unless target.product_type == 'com.apple.product-type.application'

        project = aggregate.user_project
        package = project.root_object.package_references.find { |item| item.repositoryURL == URL }
        unless package
          package = project.new(Xcodeproj::Project::Object::XCRemoteSwiftPackageReference)
          package.repositoryURL = URL
          package.requirement = { 'kind' => 'exactVersion', 'version' => VERSION }
          project.root_object.package_references << package
        end

        PRODUCTS.each do |name|
          next if target.package_product_dependencies.any? { |item| item.product_name == name }

          product = project.new(Xcodeproj::Project::Object::XCSwiftPackageProductDependency)
          product.package = package
          product.product_name = name
          target.package_product_dependencies << product

          build_file = project.new(Xcodeproj::Project::Object::PBXBuildFile)
          build_file.product_ref = product
          target.frameworks_build_phase.files << build_file
        end
      end
    end
  end
end
